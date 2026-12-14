use std::env;
use std::error::Error;
use std::path::PathBuf;

use dialpay_core::{FlowState, UssdEngine};
use dialpay_storage::{EncryptedJournal, TransactionRecord};
use dialpay_ui::{home_screen, send_money_screen, DesignTokens};

fn main() -> Result<(), Box<dyn Error>> {
    let args: Vec<String> = env::args().collect();
    if args.get(1).map(|s| s.as_str()) == Some("demo") {
        run_demo()?;
        return Ok(());
    }

    println!("DialPay CLI");
    println!("Usage: cargo run -p dialpay-cli -- demo");
    Ok(())
}

fn run_demo() -> Result<(), Box<dyn Error>> {
    run_demo_with_path(PathBuf::from("dialpay-demo-journal.enc"))
}

fn run_demo_with_path(path: PathBuf) -> Result<(), Box<dyn Error>> {
    let tokens = DesignTokens::default();
    println!("UI theme primary color: {}", tokens.palette.primary);

    let home = home_screen();
    let send = send_money_screen();
    println!("Loaded screens: {:?}, {:?}", home, send);

    let mut engine = UssdEngine::new();
    let ussd_code = engine.start();
    println!("USSD start: {ussd_code}");

    let replies = ["1", "3", "alice@upi", "149.99", "1", "1234"];
    for reply in replies {
        let next = engine.submit(reply)?;
        println!("Input: {reply} -> Outbound USSD payload: {next}");
        println!("State: {:?}", engine.state());
    }

    if let FlowState::Completed(receipt) = engine.state().clone() {
        println!("Method: {}", receipt.method);
        let journal = EncryptedJournal::new(path, "dialpay-demo-key");
        journal.append(TransactionRecord::success(
            receipt.recipient,
            receipt.amount_paise,
        ))?;

        let records = journal.read_all()?;
        println!("Journal records stored: {}", records.len());
        return Ok(());
    }

    Err("flow did not complete".into())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn demo_flow_persists_record() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("demo.enc");
        run_demo_with_path(path.clone()).unwrap();

        let journal = EncryptedJournal::new(path, "dialpay-demo-key");
        let records = journal.read_all().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].recipient, "alice@upi");
    }
}
