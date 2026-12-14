#[derive(Debug, Clone, PartialEq, Eq)]
pub struct MenuOption {
    pub index: u8,
    pub label: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct UssdMenu {
    pub header: String,
    pub options: Vec<MenuOption>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ParsedUssd {
    Menu(UssdMenu),
    Message(String),
}

pub fn parse_ussd_response(input: &str) -> ParsedUssd {
    let lines: Vec<&str> = input
        .lines()
        .map(str::trim)
        .filter(|line| !line.is_empty())
        .collect();

    if lines.is_empty() {
        return ParsedUssd::Message(String::new());
    }

    let mut options = Vec::new();
    let mut header_lines = Vec::new();
    let mut seen_option = false;

    for line in &lines {
        if let Some(opt) = parse_option_line(line) {
            options.push(opt);
            seen_option = true;
        } else if !seen_option {
            header_lines.push(*line);
        }
    }

    if options.is_empty() {
        ParsedUssd::Message(lines.join(" "))
    } else {
        ParsedUssd::Menu(UssdMenu {
            header: header_lines.join(" "),
            options,
        })
    }
}

fn parse_option_line(line: &str) -> Option<MenuOption> {
    let trimmed = line.trim();
    if trimmed.is_empty() {
        return None;
    }

    let mut end_idx = 0;
    for (idx, ch) in trimmed.char_indices() {
        if ch.is_ascii_digit() {
            end_idx = idx + ch.len_utf8();
        } else {
            break;
        }
    }

    if end_idx == 0 {
        return None;
    }

    let index = trimmed[..end_idx].parse::<u8>().ok()?;
    let label = trimmed[end_idx..]
        .trim_start_matches(['.', ')', ':', '-', ' '])
        .trim();

    if label.is_empty() {
        return None;
    }

    Some(MenuOption {
        index,
        label: label.to_string(),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_menu_with_header() {
        let response = "Welcome to *99#\n1. Send Money\n2. Check Balance\n3. Exit";
        let parsed = parse_ussd_response(response);

        match parsed {
            ParsedUssd::Menu(menu) => {
                assert_eq!(menu.header, "Welcome to *99#");
                assert_eq!(menu.options.len(), 3);
                assert_eq!(menu.options[0].index, 1);
                assert_eq!(menu.options[0].label, "Send Money");
            }
            _ => panic!("expected menu"),
        }
    }

    #[test]
    fn parses_message_only_response() {
        let parsed = parse_ussd_response("Transaction successful");
        assert_eq!(
            parsed,
            ParsedUssd::Message("Transaction successful".to_string())
        );
    }

    #[test]
    fn parses_option_with_bracket_style() {
        let parsed = parse_ussd_response("Main Menu\n1) Send\n2) Balance");
        match parsed {
            ParsedUssd::Menu(menu) => {
                assert_eq!(menu.options[0].label, "Send");
                assert_eq!(menu.options[1].label, "Balance");
            }
            _ => panic!("expected menu"),
        }
    }
}
