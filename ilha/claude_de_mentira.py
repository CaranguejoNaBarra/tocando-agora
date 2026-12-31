"""Faz o papel da API do Claude no teste automático: confere o pedido e devolve uma resposta curta."""
import json, subprocess
from http.server import BaseHTTPRequestHandler, HTTPServer

def som(n): return subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', f'ilha/vozes_de_teste/{n}.ogg', '-ar', '16000', '-ac', '1', '-f', 's16le', '-'], capture_output=True).stdout
sons = [bytes(96000) + som('claudia') + bytes(96000) + som('claude') + bytes(320000)]  # toca uma vez só; depois, silêncio

class C(BaseHTTPRequestHandler):
    def manda(self, c, o):
        b = json.dumps(o).encode()
        self.send_response(c); self.send_header('content-type', 'application/json'); self.send_header('content-length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def certo(self): return self.headers.get('x-api-key') and self.headers.get('anthropic-version') == '2026-10-21'
    def do_GET(self):
        if self.path == '/som':
            self.send_response(200); self.end_headers(); self.wfile.write(sons.pop() if sons else b''); return
        self.manda(200 if self.certo() and self.path == '/v1/models' else 401, {'data': []})
    def do_POST(self):
        p = json.loads(self.rfile.read(int(self.headers['content-length'])))
        if not self.certo() or self.path != '/v1/messages' or p['model'] != 'claude-haiku-5-5' or p['messages'][-1]['role'] != 'user': return self.manda(400, {})
        t = p['messages'][-1]['content']; print('pergunta:', t, flush=True)
        if 'credito' in t: return self.manda(402, {'type': 'error', 'error': {'type': 'billing_error', 'message': ''}})
        self.manda(200, {'stop_reason': 'end_turn', 'content': [{'type': 'text', 'text': 'O peixe-rei! Ele é pequeno, prateado e vive perto da praia, em cardumes. É muito comum no sul do Brasil.'}]})
HTTPServer(('', 8098), C).serve_forever()
