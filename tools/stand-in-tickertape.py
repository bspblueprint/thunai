#!/usr/bin/env python3
"""A stand-in for Tickertape's sign-in, for the test phones: it behaves as the MCP and OAuth standards say, and nothing of the real one is asked. Its codes and keys are made up at
random and never printed; with SECRETS=file they are written there, to look for them in the phone's log. The page that it opens goes back to the phone by itself after some seconds, as if someone had signed in and allowed the app.

stand-in-tickertape.py [port] [seconds]"""
import base64, hashlib, json, os, secrets, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlencode, urlsplit

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
WAIT = int(sys.argv[2]) if len(sys.argv) > 2 else 25
ME = f"http://10.0.2.2:{PORT}"
clients, codes = {}, {}


def secret(text):
    if text and os.environ.get("SECRETS"):
        with open(os.environ["SECRETS"], "a") as f:
            f.write(text + "\n")
    return text


class Page(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    timeout = 15  # a connection that isn't used is closed, as real servers do

    def say(self, code, body, kind="application/json"):
        data = (body if isinstance(body, str) else json.dumps(body)).encode()
        self.send_response(code)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *a):
        pass

    def note(self, text):
        print(time.strftime("%H:%M:%S"), text, flush=True)

    def body(self):
        return self.rfile.read(int(self.headers.get("Content-Length") or 0)).decode()

    def do_GET(self):
        u = urlsplit(self.path)
        if u.path == "/.well-known/oauth-protected-resource":
            return self.say(200, {"resource": ME, "authorization_servers": [ME]})
        if u.path == "/.well-known/oauth-authorization-server":
            return self.say(200, {"authorization_endpoint": f"{ME}/authorize", "token_endpoint": f"{ME}/token", "registration_endpoint": f"{ME}/register"})
        if u.path != "/authorize":
            return self.say(404, "", "text/plain")
        q = {k: v[0] for k, v in parse_qs(u.query).items()}
        if clients.get(q.get("client_id")) != q.get("redirect_uri") or q.get("code_challenge_method") != "S256" or q.get("resource") != ME:
            self.note("authorize: refused")
            return self.say(400, "This app isn't known here.", "text/plain")
        code = secret(secrets.token_urlsafe(24))
        codes[code] = (q, time.time() + WAIT + 300)
        self.note(f"authorize: page shown, scope {q['scope']}")
        back = q["redirect_uri"] + "?" + urlencode({"code": code, "state": q["state"]})
        self.say(200, f"<!doctype html><meta name=viewport content='width=device-width'><title>Stand-in</title><h1>Signing in</h1><p>Goes back by itself.<script>setTimeout(function () {{ location.href = {json.dumps(back)} }}, {WAIT * 1000})</script>", "text/html")

    def do_POST(self):
        body = self.body()
        if self.path == "/register":
            o = json.loads(body)
            name = secrets.token_hex(8)
            clients[name] = o["redirect_uris"][0]
            self.note("register: ok")
            return self.say(201, {"client_id": name})
        if self.path != "/token":
            return self.say(404, "", "text/plain")
        f = {k: v[0] for k, v in parse_qs(body).items()}
        secret(f.get("code_verifier"))
        q, until = codes.pop(f.get("code"), ({}, 0))
        proof = base64.urlsafe_b64encode(hashlib.sha256(f.get("code_verifier", "").encode()).digest()).decode().rstrip("=")
        ok = time.time() < until and proof == q.get("code_challenge") and all(f.get(k) == q.get(k) for k in ("client_id", "redirect_uri", "resource"))
        self.note("token: given" if ok else "token: refused")
        if not ok:
            return self.say(400, {"error": "invalid_grant"})
        self.say(200, {"access_token": secret(secrets.token_urlsafe(24)), "refresh_token": secret(secrets.token_urlsafe(24)), "expires_in": 3600, "scope": q["scope"]})


ThreadingHTTPServer(("127.0.0.1", PORT), Page).serve_forever()
