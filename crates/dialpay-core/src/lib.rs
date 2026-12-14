mod parser;

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use thiserror::Error;
use uuid::Uuid;

pub use parser::{parse_ussd_response, MenuOption, ParsedUssd, UssdMenu};

pub const USSD_ENTRY_CODE: &str = "*99#";

/// Immutable record of a completed transaction produced by the engine.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TransactionReceipt {
    pub id: Uuid,
    pub method: String,
    pub recipient: String,
    pub amount_paise: u64,
    pub completed_at: DateTime<Utc>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum SendMoneyMethod {
    MobileNumber,
    UpiId,
}

impl SendMoneyMethod {
    fn from_menu_choice(choice: u8) -> Result<Self, EngineError> {
        match choice {
            1 => Ok(Self::MobileNumber),
            3 => Ok(Self::UpiId),
            _ => Err(EngineError::UnsupportedAction),
        }
    }

    fn menu_choice(self) -> &'static str {
        match self {
            Self::MobileNumber => "1",
            Self::UpiId => "3",
        }
    }

    fn as_str(self) -> &'static str {
        match self {
            Self::MobileNumber => "mobile",
            Self::UpiId => "upi",
        }
    }
}

/// High-level state for the send-money USSD flow.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum FlowState {
    Idle,
    AwaitingMainMenu,
    AwaitingSendMoneyMethod,
    AwaitingRecipient {
        method: SendMoneyMethod,
    },
    AwaitingAmount {
        method: SendMoneyMethod,
        recipient: String,
    },
    AwaitingRemark {
        method: SendMoneyMethod,
        recipient: String,
        amount_paise: u64,
    },
    AwaitingPin {
        method: SendMoneyMethod,
        recipient: String,
        amount_paise: u64,
        remark: String,
    },
    Completed(TransactionReceipt),
    Failed(String),
}

#[derive(Debug, Error, PartialEq, Eq)]
pub enum EngineError {
    #[error("invalid state for this operation")]
    InvalidState,
    #[error("invalid input: {0}")]
    InvalidInput(String),
    #[error("unsupported action selected")]
    UnsupportedAction,
}

/// State machine that prepares outbound USSD payloads and validates user input.
#[derive(Debug, Clone)]
pub struct UssdEngine {
    state: FlowState,
}

impl Default for UssdEngine {
    fn default() -> Self {
        Self {
            state: FlowState::Idle,
        }
    }
}

impl UssdEngine {
    /// Create a new engine in `Idle` state.
    pub fn new() -> Self {
        Self::default()
    }

    pub fn state(&self) -> &FlowState {
        &self.state
    }

    /// Start a new USSD session by returning the dial code (`*99#`).
    pub fn start(&mut self) -> String {
        self.state = FlowState::AwaitingMainMenu;
        USSD_ENTRY_CODE.to_string()
    }

    pub fn parse_network_response(&self, response: &str) -> ParsedUssd {
        parse_ussd_response(response)
    }

    pub fn expected_prompt(&self) -> &'static str {
        match self.state {
            FlowState::Idle => "Tap Send Money to begin",
            FlowState::AwaitingMainMenu => "Select option 1 for Send Money",
            FlowState::AwaitingSendMoneyMethod => {
                "Select method: 1 for mobile number, 3 for UPI ID"
            }
            FlowState::AwaitingRecipient { method } => match method {
                SendMoneyMethod::MobileNumber => "Enter mobile number",
                SendMoneyMethod::UpiId => "Enter UPI ID",
            },
            FlowState::AwaitingAmount { .. } => "Enter amount in rupees",
            FlowState::AwaitingRemark { .. } => "Enter remark or 1 to skip",
            FlowState::AwaitingPin { .. } => "Enter UPI PIN",
            FlowState::Completed(_) => "Transaction complete",
            FlowState::Failed(_) => "Flow ended",
        }
    }

    /// Submit user input for the current state and get the next outbound payload.
    pub fn submit(&mut self, input: &str) -> Result<String, EngineError> {
        let value = input.trim();
        if value.is_empty() {
            return Err(EngineError::InvalidInput("empty input".to_string()));
        }

        match self.state.clone() {
            FlowState::AwaitingMainMenu => {
                let choice = value.parse::<u8>().map_err(|_| {
                    EngineError::InvalidInput("menu option must be numeric".to_string())
                })?;

                if choice != 1 {
                    self.state = FlowState::Failed("unsupported action selected".to_string());
                    return Err(EngineError::UnsupportedAction);
                }

                self.state = FlowState::AwaitingSendMoneyMethod;
                Ok("1".to_string())
            }
            FlowState::AwaitingSendMoneyMethod => {
                let choice = value.parse::<u8>().map_err(|_| {
                    EngineError::InvalidInput("menu option must be numeric".to_string())
                })?;

                let method = SendMoneyMethod::from_menu_choice(choice)?;
                self.state = FlowState::AwaitingRecipient { method };
                Ok(method.menu_choice().to_string())
            }
            FlowState::AwaitingRecipient { method } => {
                let recipient = match method {
                    SendMoneyMethod::MobileNumber => validate_mobile_recipient(value)?,
                    SendMoneyMethod::UpiId => validate_upi_id_recipient(value)?,
                };

                self.state = FlowState::AwaitingAmount {
                    method,
                    recipient: recipient.clone(),
                };
                Ok(recipient)
            }
            FlowState::AwaitingAmount { method, recipient } => {
                let amount_paise = parse_amount_to_paise(value)?;
                self.state = FlowState::AwaitingRemark {
                    method,
                    recipient,
                    amount_paise,
                };
                Ok(format_amount_for_ussd(amount_paise))
            }
            FlowState::AwaitingRemark {
                method,
                recipient,
                amount_paise,
            } => {
                let remark = sanitize_remark(value)?;
                self.state = FlowState::AwaitingPin {
                    method,
                    recipient,
                    amount_paise,
                    remark: remark.clone(),
                };
                Ok(remark)
            }
            FlowState::AwaitingPin {
                method,
                recipient,
                amount_paise,
                remark,
            } => {
                validate_pin(value)?;

                let receipt = TransactionReceipt {
                    id: Uuid::new_v4(),
                    method: method.as_str().to_string(),
                    recipient,
                    amount_paise,
                    completed_at: Utc::now(),
                };
                self.state = FlowState::Completed(receipt);
                let _ = remark;
                Ok(value.to_string())
            }
            FlowState::Idle | FlowState::Completed(_) | FlowState::Failed(_) => {
                Err(EngineError::InvalidState)
            }
        }
    }
}

pub fn validate_recipient(input: &str) -> Result<String, EngineError> {
    let value = input.trim();
    if value.contains('@') {
        return validate_upi_id_recipient(value);
    }

    validate_mobile_recipient(value)
}

pub fn validate_mobile_recipient(input: &str) -> Result<String, EngineError> {
    let value = input.trim();

    let is_all_digits = value.chars().all(|c| c.is_ascii_digit());
    let valid_len = (10..=12).contains(&value.len());
    if is_all_digits && valid_len {
        return Ok(value.to_string());
    }

    Err(EngineError::InvalidInput(
        "recipient must be a 10-12 digit mobile number".to_string(),
    ))
}

pub fn validate_upi_id_recipient(input: &str) -> Result<String, EngineError> {
    let value = input.trim();
    if value.contains('@') && value.len() >= 5 {
        return Ok(value.to_lowercase());
    }

    Err(EngineError::InvalidInput(
        "recipient must be a valid UPI ID".to_string(),
    ))
}

pub fn validate_pin(input: &str) -> Result<(), EngineError> {
    let value = input.trim();
    let valid_len = value.len() == 4 || value.len() == 6;
    if valid_len && value.chars().all(|c| c.is_ascii_digit()) {
        return Ok(());
    }

    Err(EngineError::InvalidInput(
        "UPI PIN must be 4 or 6 digits".to_string(),
    ))
}

pub fn parse_amount_to_paise(input: &str) -> Result<u64, EngineError> {
    let trimmed = input.trim();
    if trimmed.starts_with('-') {
        return Err(EngineError::InvalidInput(
            "amount cannot be negative".to_string(),
        ));
    }

    let parts: Vec<&str> = trimmed.split('.').collect();
    if parts.len() > 2 || parts[0].is_empty() {
        return Err(EngineError::InvalidInput(
            "amount format is invalid".to_string(),
        ));
    }

    let rupees = parts[0]
        .parse::<u64>()
        .map_err(|_| EngineError::InvalidInput("amount must be numeric".to_string()))?;

    let paise_part = if parts.len() == 2 {
        let frac = parts[1];
        if frac.len() > 2 || !frac.chars().all(|c| c.is_ascii_digit()) {
            return Err(EngineError::InvalidInput(
                "amount supports only two decimal places".to_string(),
            ));
        }
        if frac.len() == 1 {
            frac.parse::<u64>()
                .map_err(|_| EngineError::InvalidInput("amount must be numeric".to_string()))?
                * 10
        } else if frac.is_empty() {
            0
        } else {
            frac.parse::<u64>()
                .map_err(|_| EngineError::InvalidInput("amount must be numeric".to_string()))?
        }
    } else {
        0
    };

    let total = rupees
        .checked_mul(100)
        .and_then(|v| v.checked_add(paise_part))
        .ok_or_else(|| EngineError::InvalidInput("amount is too large".to_string()))?;

    if total == 0 {
        return Err(EngineError::InvalidInput(
            "amount must be greater than zero".to_string(),
        ));
    }

    Ok(total)
}

pub fn format_amount_for_ussd(amount_paise: u64) -> String {
    let rupees = amount_paise / 100;
    let paise = amount_paise % 100;
    if paise == 0 {
        rupees.to_string()
    } else {
        format!("{}.{:02}", rupees, paise)
    }
}

pub fn sanitize_remark(input: &str) -> Result<String, EngineError> {
    let value = input.trim();
    if value.is_empty() {
        return Ok("1".to_string());
    }

    if value.len() > 20 {
        return Err(EngineError::InvalidInput(
            "remark must be 20 characters or fewer".to_string(),
        ));
    }

    Ok(value.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_amounts() {
        assert_eq!(parse_amount_to_paise("10").unwrap(), 1000);
        assert_eq!(parse_amount_to_paise("10.5").unwrap(), 1050);
        assert_eq!(parse_amount_to_paise("10.50").unwrap(), 1050);
        assert!(parse_amount_to_paise("0").is_err());
        assert!(parse_amount_to_paise("10.500").is_err());
    }

    #[test]
    fn validates_recipient() {
        assert!(validate_recipient("alice@upi").is_ok());
        assert!(validate_recipient("9876543210").is_ok());
        assert!(validate_recipient("bad").is_err());
    }

    #[test]
    fn full_send_money_flow() {
        let mut engine = UssdEngine::new();

        assert_eq!(engine.start(), "*99#");
        assert_eq!(engine.state(), &FlowState::AwaitingMainMenu);

        assert_eq!(engine.submit("1").unwrap(), "1");
        assert_eq!(engine.state(), &FlowState::AwaitingSendMoneyMethod);

        assert_eq!(engine.submit("3").unwrap(), "3");
        assert_eq!(
            engine.state(),
            &FlowState::AwaitingRecipient {
                method: SendMoneyMethod::UpiId
            }
        );

        assert_eq!(engine.submit("alice@upi").unwrap(), "alice@upi");
        match engine.state() {
            FlowState::AwaitingAmount { method, recipient } => {
                assert_eq!(*method, SendMoneyMethod::UpiId);
                assert_eq!(recipient, "alice@upi")
            }
            _ => panic!("expected AwaitingAmount"),
        }

        assert_eq!(engine.submit("250.75").unwrap(), "250.75");
        match engine.state() {
            FlowState::AwaitingRemark {
                method,
                recipient,
                amount_paise,
            } => {
                assert_eq!(*method, SendMoneyMethod::UpiId);
                assert_eq!(recipient, "alice@upi");
                assert_eq!(*amount_paise, 25075);
            }
            _ => panic!("expected AwaitingRemark"),
        }

        assert_eq!(engine.submit("Dinner").unwrap(), "Dinner");
        match engine.state() {
            FlowState::AwaitingPin {
                method,
                recipient,
                amount_paise,
                remark,
            } => {
                assert_eq!(*method, SendMoneyMethod::UpiId);
                assert_eq!(recipient, "alice@upi");
                assert_eq!(*amount_paise, 25075);
                assert_eq!(remark, "Dinner");
            }
            _ => panic!("expected AwaitingPin"),
        }

        assert_eq!(engine.submit("1234").unwrap(), "1234");
        match engine.state() {
            FlowState::Completed(receipt) => {
                assert_eq!(receipt.method, "upi");
                assert_eq!(receipt.recipient, "alice@upi");
                assert_eq!(receipt.amount_paise, 25075);
            }
            _ => panic!("expected Completed state"),
        }
    }

    #[test]
    fn rejects_invalid_state_submit() {
        let mut engine = UssdEngine::new();
        let err = engine.submit("1").unwrap_err();
        assert_eq!(err, EngineError::InvalidState);
    }
}
