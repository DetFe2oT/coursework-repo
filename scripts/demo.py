"""Подготовить турнир из восьми команд к полуфиналам через локальный API."""

import json
import os
from datetime import date
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


BASE = "http://127.0.0.1:" + os.getenv("TOURNAMENT_PORT", "18080")
TEAMS = ("Тайга", "Метеор", "Шторм", "Соколы", "Полюс", "Волки", "Импульс", "Спектр")


def post(path, data=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["X-Organizer-Token"] = token
    body = json.dumps(data).encode() if data is not None else None
    request = Request(BASE + path, data=body, headers=headers, method="POST")
    with urlopen(request, timeout=10) as response:
        return json.load(response), response.headers


def prepare():
    tournament, headers = post("/api/tournaments", {
        "name": "Кубок кампуса",
        "discipline": "Dota 2",
        "tournamentDate": date.today().isoformat(),
    })
    path = headers["Location"]
    token = headers["X-Organizer-Token"]
    print("Организатор (закрытая ссылка)", BASE + headers["X-Organizer-Link"])
    print("Зритель", BASE + "/tournament.html?id=" + str(tournament["id"]))

    for name in TEAMS:
        post(path + "/teams", {"name": name}, token)
    matches, _ = post(path + "/bracket", token=token)
    scores = [(2, 0), (1, 2), (0, 2), (2, 1)]
    for match in matches:
        if match["roundNumber"] == 1:
            first, second = scores[match["position"]]
            post(f"{path}/matches/{match['id']}/result",
                 {"firstTeamScore": first, "secondTeamScore": second}, token)
    print("Четвертьфиналы сыграны. Можно вводить счёт полуфиналов.")


if __name__ == "__main__":
    try:
        prepare()
    except HTTPError as error:
        raise SystemExit(f"API вернул HTTP {error.code} при запросе {error.url}")
    except (URLError, TimeoutError) as error:
        raise SystemExit(f"Проверьте запуск TourneyHub на {BASE}. {error}")
