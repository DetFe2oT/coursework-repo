export const api = "/api/tournaments";
export const statuses = {DRAFT: "Черновик", IN_PROGRESS: "Идёт", FINISHED: "Завершён"};

export async function request(url, {method = "GET", data, token} = {}) {
    const headers = {};
    if (data) headers["Content-Type"] = "application/json";
    if (token) headers["X-Organizer-Token"] = token;
    const response = await fetch(url, {method, headers, body: JSON.stringify(data), redirect: "error", cache: "no-store"})
        .catch(() => { throw new Error("Сервер недоступен. Проверьте соединение и повторите попытку."); });
    const body = response.status === 204 ? null : await response.json().catch(() => null);
    if (!response.ok) {
        const message = {403: "Нет доступа. Проверьте ссылку организатора.", 404: "Запись не найдена."};
        throw new Error(message[response.status] || body?.detail || "Не удалось выполнить запрос.");
    }
    if (response.status !== 204 && body === null) throw new Error("Не удалось прочитать ответ сервера.");
    return {body, headers: response.headers};
}

export function element(tag, className = "", text = "") {
    const node = document.createElement(tag);
    node.className = className;
    node.textContent = text;
    return node;
}

export function icon(name) {
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    const use = document.createElementNS(svg.namespaceURI, "use");
    use.setAttribute("href", "/icons.svg#" + name);
    svg.setAttribute("aria-hidden", "true");
    svg.append(use);
    return svg;
}

export function badge(status) {
    return element("span", "badge " + status, statuses[status]);
}

export function dateLabel(date) {
    const label = element("time", "inline", new Date(date + "T00:00:00").toLocaleDateString("ru-RU", {
        day: "numeric", month: "long", year: "numeric"
    }));
    label.dateTime = date;
    label.prepend(icon("date"));
    return label;
}

export function showInfo(tournament) {
    document.title = tournament.name + " · TourneyHub";
    document.querySelector("h1").textContent = tournament.name;
    document.querySelector("#meta").replaceChildren(badge(tournament.status),
        element("strong", "", tournament.discipline), dateLabel(tournament.tournamentDate));
}

export function showError(message) {
    const box = document.querySelector("#error");
    box.textContent = message;
    if (message) box.scrollIntoView({block: "nearest"});
}
