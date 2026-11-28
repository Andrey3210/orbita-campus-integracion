"""Prueba HTTP real de los 10 minutos de inactividad. Ejecutar solo en el entorno demo local."""
import http.cookiejar
import json
import time
import urllib.request
import urllib.error

base = 'http://127.0.0.1:8080'
# ORBITA_TEST_BASE_URL permite usar otro puerto de la instalación local aislada.
import os
base = os.environ.get('ORBITA_TEST_BASE_URL', base)
if not (base.startswith('http://127.0.0.1:') or base.startswith('http://localhost:')):
    raise SystemExit('Esta prueba usa cuentas demo y solo se admite en localhost.')
jar = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
def request(path, method='GET', body=None, headers=None):
    req = urllib.request.Request(base + '/api' + path, method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={'Content-Type': 'application/json', **(headers or {})})
    try:
        with opener.open(req) as response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        return error.code, None
status, csrf = request('/auth/csrf')
assert status == 200
status, perfil = request('/auth/login', 'POST',
    {'correo': 'docente@unmsm.edu.pe', 'clave': 'OrbitaDocente2026!'},
    {csrf['headerName']: csrf['token']})
assert status == 200, 'No se pudo ingresar con la cuenta docente demo'
status, config = request('/auth/ping')
assert status == 200 and config['inactividadSegundos'] == 600, config
assert any('HttpOnly' in c._rest for c in jar), 'La cookie debe ser HttpOnly'
print('Sesión HTTP válida; timeout real: 600 segundos; cookie HttpOnly.', flush=True)
print('Esperando 605 segundos sin enviar solicitudes ni mantener viva la sesión…', flush=True)
inicio = time.monotonic()
while time.monotonic() - inicio < 605:
    time.sleep(min(30, 605 - (time.monotonic() - inicio)))
status, _ = request('/auth/me')
assert status == 401, f'Se esperaba 401 después de la inactividad, se obtuvo {status}'
print('OK: tras 605 segundos sin solicitudes, el servidor rechaza la sesión con HTTP 401.', flush=True)
