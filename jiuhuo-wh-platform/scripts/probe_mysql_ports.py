import socket
for port in (3306, 3307, 3308):
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.settimeout(5)
    try:
        s.connect(("<erp-db-host>", port))
        data = s.recv(64)
        print(port, "handshake:", data[:40])
    except Exception as e:
        print(port, "FAIL:", type(e).__name__, e)
    finally:
        s.close()
