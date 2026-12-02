#!/usr/bin/env python3
"""Prueba integral. Ejecutar contra una base MySQL de prueba recién inicializada."""
import datetime as dt
import http.cookiejar
import io
import json
import os
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zipfile
from xml.sax.saxutils import escape

BASE = os.environ.get("API_URL", "http://localhost:8080")
TODAY = dt.datetime.now(dt.timezone.utc).date()
DAY = TODAY.isoformat()
START = (TODAY - dt.timedelta(days=30)).isoformat()
MONTH = TODAY.replace(day=1).isoformat()

class Client:
    def __init__(self):
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def call(self, route, method="GET", data=None, expected=200, headers=None, protect=True):
        params = dict(headers or {})
        if method != "GET" and protect:
            token = self.call("/auth/csrf")
            params[token["header"]] = token["token"]
        if isinstance(data, dict):
            params["Content-Type"] = "application/json"
            data = json.dumps(data).encode()
        req = urllib.request.Request(BASE + "/api" + route, data=data, method=method, headers=params)
        try:
            response = self.opener.open(req, timeout=45)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            content = response.read()
            assert response.code == expected, (method, route, expected, response.code, content[:500])
            if "json" in response.headers.get("Content-Type", "") and content:
                return json.loads(content)
            return content

    def login(self, username, password):
        return self.call("/auth/login", "POST", urllib.parse.urlencode(
            {"username": username, "password": password}).encode(),
            204, {"Content-Type": "application/x-www-form-urlencoded"})

    def add(self, route, data):
        return self.call(route, "POST", data, 201)

def workbook(headers, data):
    buff = io.BytesIO()
    with zipfile.ZipFile(buff, "w", zipfile.ZIP_DEFLATED) as out:
        out.writestr("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>""")
        out.writestr("_rels/.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>""")
        out.writestr("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets><sheet name="Datos" sheetId="1" r:id="rId1"/></sheets>
        </workbook>""")
        out.writestr("xl/_rels/workbook.xml.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
        </Relationships>""")
        xml_rows = []
        for index, values in enumerate([headers, data], 1):
            cells = "".join(f'<c r="{chr(65 + c)}{index}" t="inlineStr"><is><t>{escape(str(value))}</t></is></c>'
                            for c, value in enumerate(values))
            xml_rows.append(f'<row r="{index}">{cells}</row>')
        out.writestr("xl/worksheets/sheet1.xml",
                     '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>'
                     + "".join(xml_rows) + "</sheetData></worksheet>")
    return buff.getvalue()

def upload(client, unit, number):
    headers = ["nombres", "apellido_paterno", "apellido_materno", "tipo_documento", "numero_documento",
               "pais_documento_codigo", "pais_origen_codigo", "iglesia_id", "fecha_ingreso", "fecha_nacimiento", "correo"]
    blob = workbook(headers, ["Elena", "Solís", "", "DNI", number, "PE", "PE", unit, START, "", ""])
    boundary = "imssdarm-prueba-" + uuid.uuid4().hex
    chunks = [f'--{boundary}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
              for k, v in {"tipo":"FELIGRESES", "unidadId":unit}.items()]
    chunks.append((f'--{boundary}\r\nContent-Disposition: form-data; name="archivo"; filename="feligreses.xlsx"\r\n'
                   'Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\r\n\r\n').encode()
                  + blob + f"\r\n--{boundary}--\r\n".encode())
    return client.call("/importaciones", "POST", b"".join(chunks), 201,
                       {"Content-Type": f"multipart/form-data; boundary={boundary}"})

def main():
    c = Client()
    c.call("/salud")
    c.call("/feligreses", expected=401)
    c.call("/auth/login", "POST", b"username=x", expected=403, protect=False)
    c.login(os.environ["IMSSDARM_BOOTSTRAP_USER"], os.environ["IMSSDARM_BOOTSTRAP_PASSWORD"])
    me = c.call("/auth/yo")
    assert me["administrador_global"]
    root = me["asignaciones"][0]["unidad_id"]
    pe = c.add("/unidades", {"nivel":2,"padre_id":root,"codigo":"PER","nombre":"Perú","pais_codigo":"PE"})["id"]
    union = c.add("/unidades", {"nivel":3,"padre_id":pe,"codigo":"UN-N","nombre":"Unión Norte"})["id"]
    association = c.add("/unidades", {"nivel":4,"padre_id":union,"codigo":"ASC","nombre":"Asoc. San Martín"})["id"]
    origin = c.add("/unidades", {"nivel":5,"padre_id":association,"codigo":"CT","nombre":"Central Tarapoto"})["id"]
    target = c.add("/unidades", {"nivel":5,"padre_id":association,"codigo":"MO","nombre":"Morales"})["id"]
    empty = c.add("/unidades", {"nivel":5,"padre_id":association,"codigo":"NE","nombre":"Nueva Esperanza"})["id"]
    c.call(f"/unidades/{origin}/traducciones/en", "PUT", {"nombre":"Central Church"}, 400)
    c.add("/catalogos/idiomas", {"codigo":"en","nombre":"English"})
    c.call(f"/unidades/{origin}/traducciones/en", "PUT", {"nombre":"Central Church"}, 204)
    c.call(f"/unidades/{origin}/configuracion", "PUT", {"zona_horaria_iana":"America/Lima","moneda_codigo":"PEN"}, 204)

    member = {"nombres":"Ana","apellido_paterno":"García","tipo_documento":"DNI","numero_documento":"90000001",
              "pais_documento_codigo":"PE","pais_origen_codigo":"PE","iglesia_id":origin,"fecha_ingreso":START}
    anna = c.add("/feligreses", member)["id"]
    c.call("/feligreses", "POST", member, 409)
    other = c.add("/feligreses", member | {"nombres":"Carlos","numero_documento":"90000002","iglesia_id":target})["id"]
    assert c.call(f"/feligreses/{anna}")["condicion"] == "ESCUELA_SABATICA"
    family = c.add(f"/feligreses/{anna}/curriculo/familiares", {"parentesco":"Hermana","nombres_completos":"Lucía García"})["id"]
    c.call(f"/feligreses/{anna}/curriculo/familiares/{family}/archivar", "POST", {"motivo":"Corrección"}, 204)
    assert not c.call(f"/feligreses/{anna}/curriculo/familiares")
    c.call(f"/feligreses/{anna}/curriculo/familiares/{family}/restaurar", "POST", expected=204)
    minister = c.add("/catalogos/ministros", {"nombres":"Samuel","apellidos":"Reed","origen":"EXTERNO",
                                             "funcion":"PASTOR_INVITADO","pais_codigo":"PE"})["id"]
    c.add(f"/feligreses/{anna}/bautismo", {"fecha_bautismo":DAY,"ministro_id":minister,"iglesia_bautismo_id":origin})

    role = c.add("/catalogos/cargos", {"nombre":"Secretaría","tipo":"ADMINISTRATIVO","nivel":5})["id"]
    term = c.add("/elecciones", {"unidad_id":origin,"fecha_eleccion":DAY,"fecha_desde":DAY,
                                "fecha_hasta":(TODAY+dt.timedelta(days=30)).isoformat()})["id"]
    c.call(f"/elecciones/{term}/oficiales", "POST", {"cargo_id":role,"feligres_id":other,"fecha_inicio":DAY}, 409)
    c.add(f"/elecciones/{term}/oficiales", {"cargo_id":role,"feligres_id":anna,"fecha_inicio":DAY})
    assert c.call(f"/reportes/OFICIALES?unidad_id={origin}")["filas"]

    profile = c.add("/admin/perfiles", {"nombre":"Secretaría de prueba"})["id"]
    c.call(f"/admin/perfiles/{profile}/permisos/FELIGRESES/VER", "PUT", {"habilitado":True}, 204)
    staffpass = "Local-Only-" + uuid.uuid4().hex
    staff_id = c.add("/admin/usuarios", {"nombre_usuario":"secretaria.prueba","nombres":"Luisa","apellidos":"Reyes",
                                        "contrasena":staffpass,"perfil_id":profile,"unidad_id":origin})["id"]
    staff = Client()
    staff.login("secretaria.prueba", staffpass)
    assert {item["id"] for item in staff.call("/feligreses")} == {anna}
    staff.call(f"/feligreses/{other}", expected=403)
    staff.call("/feligreses", "POST", member, 403)

    t = c.add("/traslados", {"iglesia_origen_id":origin,"iglesia_destino_id":target,"feligreses":[anna]})["id"]
    c.call("/traslados", "POST", {"iglesia_origen_id":origin,"iglesia_destino_id":target,"feligreses":[anna]}, 409)
    c.call(f"/iglesias/{origin}/baja", "POST", {"version_fila":0,"fecha_baja":DAY,"motivo":"Cierre"}, 409)
    c.call(f"/traslados/{t}/resolver", "POST", {"estado":"ACEPTADO","version_fila":0})
    assert c.call(f"/feligreses/{anna}")["iglesia_id"] == target
    assert len(c.call(f"/feligreses/{anna}/historial")["afiliaciones"]) == 2
    staff.call(f"/feligreses/{anna}", expected=403)

    asset = c.add("/bienes", {"iglesia_id":empty,"nombre":"Salón","tipo_bien":"INMUEBLE","tipo_tenencia":"ALQUILADO",
                            "fecha_alta":START})["id"]
    c.call(f"/iglesias/{empty}/baja", "POST", {"version_fila":0,"fecha_baja":DAY,"motivo":"Cierre"}, 409)
    c.call(f"/bienes/{asset}/movimientos", "POST", {"tipo":"DEVOLUCION","fecha_movimiento":DAY,"motivo":"Fin de alquiler",
                                                   "version_fila":0})
    c.call(f"/iglesias/{empty}/baja", "POST", {"version_fila":0,"fecha_baja":DAY,"motivo":"Cierre"})
    c.call(f"/unidades/{empty}/restaurar", "POST", {"version_fila":1,"motivo":"Reapertura"})
    assert any(event["motivo"] == "Cierre" for event in c.call(f"/unidades/{empty}/historial")["cambios"])

    contribution = {"iglesia_receptora_id":target,"feligres_id":anna,"concepto":"DIEZMO","monto":150.50,"fecha_aporte":DAY}
    key = {"Idempotency-Key":str(uuid.uuid4())}
    paid = c.call("/aportes", "POST", contribution, 201, key)
    assert c.call("/aportes", "POST", contribution, 201, key)["id"] == paid["id"]
    receipt = c.add("/documentos", {"tipo":"CONSTANCIA_APORTE","referencia_id":paid["id"]})
    assert c.call(f"/documentos/{receipt['id']}/archivo").startswith(b"%PDF")
    c.call(f"/aportes/{paid['id']}/anular","POST",{"version_fila":0,"motivo":"Rectificación"})

    act = c.add("/actividades", {"iglesia_id":target,"periodo_tipo":"MENSUAL","periodo_inicio":MONTH,
                                 "personas_visitadas":26,"enfermos_visitados":8})
    c.call("/actividades", "POST", {"iglesia_id":target,"periodo_tipo":"MENSUAL","periodo_inicio":MONTH}, 409)
    mission = c.call(f"/reportes/MISION_TRIMESTRAL?unidad_id={association}&desde={MONTH}&hasta={DAY}")
    assert mission["filas"][0]["personas_visitadas"] == 26
    c.call(f"/actividades/{act['id']}/archivar","POST",{"version_fila":0,"motivo":"Repaso"})
    c.call(f"/actividades/{act['id']}/restaurar","POST",{"version_fila":1})
    report = c.add("/reportes/FELIGRESIA/exportaciones",{"formato":"XLSX","filtros":{"unidad_id":association}})
    assert c.call(f"/reportes/exportaciones/{report['id']}/archivo").startswith(b"PK")

    assert c.call("/importaciones/plantillas/FELIGRESES").startswith(b"PK")
    bad = upload(c,target,member["numero_documento"])
    assert bad["estado"] == "OBSERVADO"
    c.call(f"/importaciones/{bad['id']}/confirmar","POST",{"version_fila":1},409)
    batch = upload(c,target,"90000005")
    assert batch["estado"] == "VALIDADO"
    assert c.call(f"/importaciones/{batch['id']}/confirmar","POST",{"version_fila":1})["filas_importadas"] == 1
    assert c.call("/feligreses?buscar=90000005")[0]["nombres"] == "Elena"
    c.call(f"/admin/usuarios/{staff_id}/archivar","POST",{"motivo":"Fin de encargatura","version_fila":0},204)
    staff.call("/auth/yo",expected=401)
    c.call("/auth/logout","POST",expected=204)
    c.call("/auth/yo",expected=401)
    print("OK: autenticación, CSRF, alcance, feligresía, currículum, bautismo, elecciones, traslados, patrimonio, aportes, PDF, actividad, XLSX e importación.")

if __name__ == "__main__":
    main()
