package com.example.data.sample

object SampleLedgers {

    val BOFA_CHECKING_LEDGER = """
; =========================================================
; Personal Financial Ledger - Plain Text Accounting
; =========================================================

option "title" "Personal Financial Ledger"
option "operating_currency" "USD"

; --- Account Opening Declarations ---
2020-01-01 open Assets:BofA:Checking USD
2020-01-01 open Assets:BofA:Savings USD
2020-01-01 open Expenses:Coffee USD
2020-01-01 open Expenses:Groceries USD
2020-01-01 open Expenses:Transport USD
2020-01-01 open Expenses:FIXME USD
2020-01-01 open Equity:OpeningBalances USD

; --- Opening Balances ---
2026-01-01 * "Opening Balance" "Initial account balances"
  Assets:BofA:Checking           2450.00 USD
  Assets:BofA:Savings           10000.00 USD
  Equity:OpeningBalances       -12450.00 USD

; --- Hand-Inserted Transactions (Awaiting Bank Reconciliation) ---
2026-01-12 * "Starbucks" "Morning coffee"
  Expenses:Coffee                   5.75 USD
  Assets:BofA:Checking             -5.75 USD

2026-01-15 * "Online Transfer from Savings" "Monthly transfer"
  Assets:BofA:Checking            250.00 USD
  Assets:BofA:Savings            -250.00 USD

2026-01-20 * "Target" "Household items"
  Expenses:FIXME                   84.50 USD
  Assets:BofA:Checking            -84.50 USD
""".trimIndent()

    val MINIMAL_2_ACCOUNT_1_TXN = BOFA_CHECKING_LEDGER
    val HOUSEHOLD_LEDGER = BOFA_CHECKING_LEDGER
}
