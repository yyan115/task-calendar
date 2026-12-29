#!/usr/bin/env python3
"""Serves HTTPS with a certificate that no authority signed, for the test that the app refuses it.

Usage: tls-stub.py <certificate> <key>
"""

import http.server
import ssl
import sys

PORT = 8443


def main() -> None:
    """Serve until stopped."""
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(sys.argv[1], sys.argv[2])
    address = ("127.0.0.1", PORT)
    with http.server.ThreadingHTTPServer(address, http.server.BaseHTTPRequestHandler) as server:
        server.socket = context.wrap_socket(server.socket, server_side=True)
        server.serve_forever()


if __name__ == "__main__":
    main()
