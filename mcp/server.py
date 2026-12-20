#!/usr/bin/env python3
"""Small dependency-free stdio MCP client for the Bill API."""
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

BASE_URL = os.environ.get("BILL_API_URL", "https://maatbalance.com.br").rstrip("/")
TOKEN_PATH = Path.home() / ".config" / "bill" / "mcp-token"
TOKEN = os.environ.get("BILL_MCP_TOKEN", "")
if not TOKEN and TOKEN_PATH.exists():
    TOKEN = TOKEN_PATH.read_text(encoding="utf-8").strip()

TOOLS = [
    {"name": "listar_categorias", "description": "Lista as categorias disponíveis para despesas.", "inputSchema": {"type": "object", "properties": {}}},
    {"name": "lancar_despesa", "description": "Lança uma despesa no Bill. Consulte as categorias primeiro. Sem mês e ano, o Bill aplica a referência padrão. Esclareça valores ou categorias ambíguas antes de lançar.", "inputSchema": {"type": "object", "properties": {"valor": {"type": "number", "exclusiveMinimum": 0}, "categoria": {"type": "string"}, "comentario": {"type": "string"}, "mes": {"type": "integer", "minimum": 1, "maximum": 12}, "ano": {"type": "integer", "minimum": 1}, "parcelas": {"type": "integer", "minimum": 1, "maximum": 48}}, "required": ["valor", "categoria"]}},
]

def bill(path, payload=None):
    if not BASE_URL or not TOKEN:
        raise RuntimeError("Configure ~/.config/bill/mcp-token ou BILL_MCP_TOKEN.")
    data = None if payload is None else json.dumps(payload).encode()
    req = urllib.request.Request(BASE_URL + "/api/mcp" + path, data=data,
        headers={"Authorization": "Bearer " + TOKEN, "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=20) as response:
            return json.loads(response.read())
    except urllib.error.HTTPError as exc:
        raise RuntimeError("Bill respondeu HTTP " + str(exc.code)) from exc

def dispatch(message):
    method = message.get("method")
    ident = message.get("id")
    if method == "notifications/initialized":
        return None
    if method == "initialize":
        result = {"protocolVersion": "2024-11-05", "capabilities": {"tools": {}}, "serverInfo": {"name": "bill", "version": "1.0.0"}}
    elif method == "ping":
        result = {}
    elif method == "tools/list":
        result = {"tools": TOOLS}
    elif method == "tools/call":
        params = message.get("params", {})
        args = params.get("arguments", {})
        if params.get("name") == "listar_categorias":
            value = bill("/categories")
        elif params.get("name") == "lancar_despesa":
            value = bill("/costs", {"value": args["valor"], "categoryId": args["categoria"], "comment": args.get("comentario", ""), "month": args.get("mes"), "year": args.get("ano"), "installments": args.get("parcelas", 1)})
        else:
            raise ValueError("Ferramenta desconhecida.")
        result = {"content": [{"type": "text", "text": json.dumps(value, ensure_ascii=False)}]}
    else:
        if ident is None:
            return None
        return {"jsonrpc": "2.0", "id": ident, "error": {"code": -32601, "message": "Method not found"}}
    return {"jsonrpc": "2.0", "id": ident, "result": result} if ident is not None else None

for line in sys.stdin:
    try:
        message = json.loads(line)
        response = dispatch(message)
        if response is not None:
            print(json.dumps(response, ensure_ascii=False), flush=True)
    except Exception as exc:
        ident = message.get("id") if "message" in locals() else None
        if ident is not None:
            print(json.dumps({"jsonrpc": "2.0", "id": ident, "error": {"code": -32000, "message": str(exc)}}, ensure_ascii=False), flush=True)
