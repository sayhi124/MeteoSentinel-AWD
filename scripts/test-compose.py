"""Exercise a fresh MeteoSentinel Compose stack. Only deletes fixtures created by this run."""
import argparse
import datetime
import json
import os
import time
import uuid
from urllib import error, parse, request

GATEWAY = "http://localhost:8180"
REGISTRY = "http://localhost:8762/eureka/apps"
TOKEN_URL = "http://localhost:8088/realms/meteosentinel/protocol/openid-connect/token"
SERVICES = {"weather", "forecast", "air-quality", "activity", "user", "datahub"}
TOKEN = None


def send(method, url, data=None, headers=None):
    req = request.Request(url, data=data, method=method, headers=headers or {})
    try:
        with request.urlopen(req, timeout=12) as response:
            return response.status, response.read()
    except error.HTTPError as ex:
        return ex.code, ex.read()


def api(method, path, body=None, status=200, authenticated=True, extra=None):
    headers = {"Accept": "application/json", **(extra or {})}
    if authenticated:
        headers["Authorization"] = "Bearer " + TOKEN
    if body is not None:
        headers["Content-Type"] = "application/json"
    code, response = send(method, GATEWAY + path, None if body is None else json.dumps(body).encode(), headers)
    assert code == status, f"{method} {path}: expected {status}, received {code} {response[:200]!r}"
    return json.loads(response) if response else None


def wait_for(description, check, seconds=360):
    end = time.monotonic() + seconds
    last = None
    while time.monotonic() < end:
        try:
            value = check()
            if value:
                print("PASS", description, flush=True)
                return value
        except (OSError, ValueError, AssertionError, KeyError) as exc:
            last = exc
        time.sleep(3)
    raise RuntimeError(f"Timed out: {description} ({last})")


def token():
    form = parse.urlencode({"grant_type": "client_credentials", "client_id": "meteosentinel-cli",
                            "client_secret": os.environ["METEO_CLIENT_SECRET"], "scope": "activity.write"}).encode()
    code, body = send("POST", TOKEN_URL, form, {"Content-Type": "application/x-www-form-urlencoded"})
    return json.loads(body)["access_token"] if code == 200 else None


def registered(min_forecasts):
    code, body = send("GET", REGISTRY, headers={"Accept": "application/json"})
    if code != 200:
        return False
    counts = {}
    for app in json.loads(body)["applications"]["application"]:
        instances = app["instance"]
        if isinstance(instances, dict):
            instances = [instances]
        counts[app["name"].lower()] = sum(item["status"] == "UP" for item in instances)
    return all(counts.get(s + "-service", 0) for s in SERVICES) and counts["forecast-service"] >= min_forecasts


def run(min_forecasts):
    global TOKEN
    TOKEN = wait_for("Keycloak client credentials", token)
    wait_for("Eureka registrations and Forecast replicas", lambda: registered(min_forecasts))
    for path in ("weather", "forecasts", "air-quality", "activities", "users", "datahub"):
        wait_for("Gateway route " + path, lambda: api("GET", f"/api/{path}/design").get("businessImplemented"))
    TOKEN = wait_for("Renew API token", token)
    seen = set()
    def balanced():
        seen.add(api("GET", "/api/forecasts/design")["instanceId"])
        return len(seen) >= min_forecasts
    wait_for("Gateway reaches distinct Forecast instances", balanced, 90)
    api("POST", "/api/weather/TEST/history", {}, 401, authenticated=False)
    city = "TEST-" + uuid.uuid4().hex[:10].upper()
    now = datetime.datetime.now(datetime.timezone.utc).isoformat()
    base = {"source": "integration-test", "validAt": now}
    fixtures = [
        ("/api/weather/" + city + "/history", dict(base, temperatureC=20, windKmh=4, precipitationMm=0), {"windKmh": 5}),
        ("/api/air-quality/" + city + "/history", dict(base, europeanAqi=12, pm25=3, pm10=5), {"pm25": 4}),
        ("/api/forecasts/" + city + "/runs", {"issuedAt": now, "hours": [{"validAt": now, "rainMm": 0, "apparentC": 21}]},
         {"hours": [{"validAt": now, "rainMm": 1, "apparentC": 22}]}),
        ("/api/activities", {"name": city, "description": "Outdoor walk", "category": "WALK", "durationMinutes": 30,
                             "minTemperatureC": 1, "maxTemperatureC": 30, "maxWindKmh": 20, "maxRainMm": 2, "tags": []},
         {"name": "Updated walk"}),
        ("/api/datahub/quality", {"city": city, "checkCode": "SOURCE_PRESENT", "result": "PASS"}, {"result": "UNKNOWN"}),
        ("/api/users/me", {"locale": "fr", "units": "METRIC", "favoriteCity": city}, {"locale": "en"}),
    ]
    created = []
    ids = {}
    try:
        for path, body, changes in fixtures:
            result = api("POST", path, body, 201)
            item = path if path.endswith("/me") else path + "/" + result["id"]
            created.append(item)
            ids[path] = result.get("id")
            api("GET", item)
            api("PUT", item, dict(body, **changes))
            actual = api("GET", item)
            fields = actual["details"] if path == "/api/activities" else actual
            for key, value in changes.items():
                if key == "hours":
                    assert fields[key][0]["rainMm"] == value[0]["rainMm"]
                else:
                    assert fields[key] == value
            api("GET", path)
            print("PASS create/read/update", path, flush=True)
        aid = ids["/api/activities"]
        for path in (f"/api/weather/{city}/air-quality", f"/api/air-quality/{city}/forecast",
                     f"/api/forecasts/{city}/observed", f"/api/activities/{aid}/forecast?city={city}",
                     f"/api/activities/{aid}/preferences", f"/api/users/me/activities/{aid}",
                     f"/api/datahub/sources/activities/{aid}", f"/api/air-quality/{city}/quality-reports"):
            api("GET", path)
            print("PASS service-to-service", path, flush=True)
        pub = api("POST", f"/api/activities/{aid}/publish", status=202, extra={"Idempotency-Key": str(uuid.uuid4())})
        def archived():
            entries = api("GET", "/api/datahub/events")
            matched = {e["producer"] for e in entries if e.get("cityCode") == city or e["eventId"] == pub["eventId"]}
            return matched == {"weather-service", "forecast-service", "air-quality-service", "activity-service"} and any(
                e["producer"] == "user-service" and e["eventType"] == "PreferencesChanged" for e in entries)
        wait_for("RabbitMQ delivery and ClickHouse archive", archived, 120)
    finally:
        for item in reversed(created):
            api("DELETE", item, status=204)
            api("GET", item, status=404)
            print("PASS delete", item, flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--forecast-replicas", type=int, default=1)
    parser.add_argument("--outage", action="store_true")
    parser.add_argument("--recovery", action="store_true")
    args = parser.parse_args()
    if args.outage:
        wait_for("Forecast outage returns 503", lambda: api("GET", "/api/forecasts/design", status=503, authenticated=False)["degraded"])
    elif args.recovery:
        wait_for("Forecast circuit recovers", lambda: api("GET", "/api/forecasts/design", authenticated=False)["businessImplemented"])
    else:
        run(args.forecast_replicas)
