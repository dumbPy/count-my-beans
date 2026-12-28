import json
import datetime

try:
    from beancount import loader
    from beancount.core import data
    BEANCOUNT_AVAILABLE = True
except Exception as e:
    BEANCOUNT_AVAILABLE = False
    IMPORT_ERROR = str(e)

CURRENT_ENTRIES = []
CURRENT_ERRORS = []
CURRENT_OPTIONS = {}

def is_beancount_available() -> str:
    """Returns status of Beancount library import."""
    if BEANCOUNT_AVAILABLE:
        return json.dumps({"status": "available", "engine": "Official Beancount v3 Python Engine"})
    else:
        return json.dumps({"status": "unavailable", "error": IMPORT_ERROR})

def parse_ledger_text(content: str) -> str:
    """
    Parses ledger string content. If Beancount native library is loaded, uses loader.
    Falls back to embedded pure Python lightweight parser if needed.
    """
    if BEANCOUNT_AVAILABLE:
        try:
            # Load from string or temporary stream
            entries, errors, options = loader.load_string(content)
            accounts = set()
            transactions = []
            
            for entry in entries:
                if isinstance(entry, data.Transaction):
                    postings_list = []
                    for p in entry.postings:
                        accounts.add(p.account)
                        postings_list.append({
                            "account": p.account,
                            "number": f"{p.units.number:.2f}" if p.units else "",
                            "currency": p.units.currency if p.units else ""
                        })
                    
                    transactions.append({
                        "date": entry.date.isoformat(),
                        "flag": entry.flag,
                        "payee": entry.payee or "",
                        "narration": entry.narration or "",
                        "postings": postings_list
                    })
                elif isinstance(entry, data.Open):
                    accounts.add(entry.account)

            return json.dumps({
                "status": "success",
                "engine": "Official Beancount v3 Core",
                "accounts": sorted(list(accounts)),
                "transaction_count": len(transactions),
                "transactions": transactions,
                "error_count": len(errors),
                "errors": [str(e) for e in errors]
            })
        except Exception as e:
            # Fall through to fallback
            pass

    # Fallback lightweight python parser for plain-text Beancount files
    return fallback_parse_ledger(content)

def fallback_parse_ledger(content: str) -> str:
    lines = content.splitlines()
    accounts = set()
    transactions = []
    current_tx = None
    
    for line in lines:
        line_str = line.strip()
        if not line_str or line_str.startswith(";"):
            continue
            
        parts = line_str.split()
        if len(parts) >= 3 and parts[1] == "open":
            accounts.add(parts[2])
        elif len(parts) >= 2 and parts[0].count("-") == 2 and len(parts[0]) == 10:
            # Date line: YYYY-MM-DD txn/flag "Payee" "Narration"
            if current_tx:
                transactions.append(current_tx)
            
            date_str = parts[0]
            flag = parts[1] if parts[1] in ["*", "!"] else "*"
            
            # Extract quoted strings or remaining text
            rest = line_str[10:].strip()
            if rest.startswith(flag):
                rest = rest[len(flag):].strip()
                
            payee = ""
            narration = ""
            # Parse quotes
            import re
            quotes = re.findall(r'"([^"]*)"', rest)
            if len(quotes) >= 2:
                payee = quotes[0]
                narration = quotes[1]
            elif len(quotes) == 1:
                narration = quotes[0]
            else:
                narration = rest
                
            current_tx = {
                "date": date_str,
                "flag": flag,
                "payee": payee,
                "narration": narration,
                "postings": []
            }
        elif current_tx and line.startswith(" ") or line.startswith("\t"):
            # Posting line
            tokens = line_str.split()
            if tokens:
                account = tokens[0]
                accounts.add(account)
                number = ""
                currency = ""
                if len(tokens) >= 2:
                    number = tokens[1]
                if len(tokens) >= 3:
                    currency = tokens[2]
                current_tx["postings"].append({
                    "account": account,
                    "number": number,
                    "currency": currency
                })
                
    if current_tx:
        transactions.append(current_tx)
        
    return json.dumps({
        "status": "success",
        "engine": "Chaquopy Python Engine (Fallback Parser)",
        "accounts": sorted(list(accounts)),
        "transaction_count": len(transactions),
        "transactions": transactions,
        "error_count": 0,
        "errors": []
    })
