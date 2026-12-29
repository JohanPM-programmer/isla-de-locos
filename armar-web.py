"""Convierte juego.html (usa librerías de internet) en la versión que funciona sin internet para la app y la página."""
import re, pathlib
SW = "<script>if(location.hostname.endsWith('github.io')&&'serviceWorker'in navigator)navigator.serviceWorker.register('sw.js')</script>"
aqui = pathlib.Path(__file__).parent
s = (aqui / "juego.html").read_text(encoding="utf-8")
fuentes = "".join(f"@font-face{{font-family:'Baloo 2';font-weight:{w};src:url(b{w}.woff2)}}" for w in (500, 600, 700, 800))
s, a = re.subn(r'<link rel="stylesheet" href="https://fonts[^>]+>', f'<meta name="robots" content="noindex,nofollow"><meta name="theme-color" content="#f6a987"><link rel="manifest" href="manifest.webmanifest"><link rel="icon" href="icono-192.png"><style>{fuentes}</style>{SW}', s)
s, b = re.subn(r"https://cdn\.jsdelivr\.net/npm/three@0\.160\.0/build/three\.min\.js", "three.min.js", s)
# La conexión para jugar juntos: librerías de Firebase y los datos del proyecto (nube.js)
s, c = re.subn(r'(<script src="three\.min\.js"></script>)', r'\1' + "".join(f'\n<script src="{f}"></script>' for f in ("firebase-app-compat.js", "firebase-auth-compat.js", "firebase-database-compat.js", "nube.js")), s)
assert a == b == c == 1 and "https://" not in s
(aqui / "app/src/main/assets/web/index.html").write_text(s, encoding="utf-8")
