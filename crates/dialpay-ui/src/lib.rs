use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ColorPalette {
    pub background: String,
    pub surface: String,
    pub primary: String,
    pub accent: String,
    pub text: String,
    pub warning: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Typography {
    pub title_size: u16,
    pub body_size: u16,
    pub mono_size: u16,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DesignTokens {
    pub palette: ColorPalette,
    pub typography: Typography,
    pub corner_radius: u8,
    pub spacing: u8,
}

impl Default for DesignTokens {
    fn default() -> Self {
        Self {
            palette: ColorPalette {
                background: "#090B10".to_string(),
                surface: "#131722".to_string(),
                primary: "#2CEAA3".to_string(),
                accent: "#5AA9FF".to_string(),
                text: "#EAF0FF".to_string(),
                warning: "#FF8A65".to_string(),
            },
            typography: Typography {
                title_size: 28,
                body_size: 16,
                mono_size: 14,
            },
            corner_radius: 14,
            spacing: 12,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum NodeRole {
    Header,
    Body,
    Label,
    Action,
    Feedback,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum UiNode {
    Column(Vec<UiNode>),
    Card {
        title: String,
        children: Vec<UiNode>,
    },
    Text {
        value: String,
        role: NodeRole,
    },
    Button {
        id: String,
        label: String,
    },
    Field {
        id: String,
        label: String,
        placeholder: String,
        secure: bool,
    },
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum Screen {
    Home { root: UiNode },
    SendMoney { root: UiNode },
    Confirm { root: UiNode },
    Receipt { root: UiNode },
    Error { root: UiNode },
}

pub fn home_screen() -> Screen {
    Screen::Home {
        root: UiNode::Column(vec![
            UiNode::Text {
                value: "DialPay".to_string(),
                role: NodeRole::Header,
            },
            UiNode::Card {
                title: "Offline UPI".to_string(),
                children: vec![
                    UiNode::Text {
                        value: "Cellular network required".to_string(),
                        role: NodeRole::Body,
                    },
                    UiNode::Button {
                        id: "send_money".to_string(),
                        label: "Send Money".to_string(),
                    },
                    UiNode::Button {
                        id: "check_balance".to_string(),
                        label: "Check Balance".to_string(),
                    },
                ],
            },
        ]),
    }
}

pub fn send_money_screen() -> Screen {
    Screen::SendMoney {
        root: UiNode::Column(vec![
            UiNode::Text {
                value: "Send Money".to_string(),
                role: NodeRole::Header,
            },
            UiNode::Field {
                id: "recipient".to_string(),
                label: "Recipient VPA or Mobile".to_string(),
                placeholder: "alice@upi".to_string(),
                secure: false,
            },
            UiNode::Field {
                id: "amount".to_string(),
                label: "Amount".to_string(),
                placeholder: "100.00".to_string(),
                secure: false,
            },
            UiNode::Field {
                id: "pin".to_string(),
                label: "UPI PIN".to_string(),
                placeholder: "****".to_string(),
                secure: true,
            },
            UiNode::Button {
                id: "continue".to_string(),
                label: "Continue".to_string(),
            },
        ]),
    }
}

pub fn confirm_screen(recipient: &str, amount_rupees: &str) -> Screen {
    Screen::Confirm {
        root: UiNode::Card {
            title: "Confirm payment".to_string(),
            children: vec![
                UiNode::Text {
                    value: format!("Recipient: {recipient}"),
                    role: NodeRole::Body,
                },
                UiNode::Text {
                    value: format!("Amount: ₹{amount_rupees}"),
                    role: NodeRole::Body,
                },
                UiNode::Button {
                    id: "confirm".to_string(),
                    label: "Confirm".to_string(),
                },
            ],
        },
    }
}

pub fn receipt_screen(reference: &str) -> Screen {
    Screen::Receipt {
        root: UiNode::Card {
            title: "Payment complete".to_string(),
            children: vec![UiNode::Text {
                value: format!("Reference: {reference}"),
                role: NodeRole::Feedback,
            }],
        },
    }
}

pub fn error_screen(message: &str) -> Screen {
    Screen::Error {
        root: UiNode::Card {
            title: "Something went wrong".to_string(),
            children: vec![UiNode::Text {
                value: message.to_string(),
                role: NodeRole::Feedback,
            }],
        },
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_tokens_have_primary_color() {
        let tokens = DesignTokens::default();
        assert_eq!(tokens.palette.primary, "#2CEAA3".to_string());
    }

    #[test]
    fn send_screen_has_secure_pin_field() {
        let screen = send_money_screen();
        let Screen::SendMoney { root } = screen else {
            panic!("expected send screen");
        };

        let UiNode::Column(children) = root else {
            panic!("expected column root");
        };

        let has_secure_pin = children.iter().any(|node| {
            matches!(
                node,
                UiNode::Field {
                    id,
                    secure: true,
                    ..
                } if id == "pin"
            )
        });
        assert!(has_secure_pin);
    }
}
