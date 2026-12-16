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

export function dialog(title) {
    const box = element("dialog");
    const heading = element("div", "row");
    const close = element("button", "square");
    close.setAttribute("aria-label", "Закрыть");
    close.append(icon("close"));
    close.onclick = () => box.close();
    heading.append(element("h2", "", title), close);
    box.setAttribute("aria-label", title);
    box.append(heading);
    box.onclose = () => box.remove();
    document.body.append(box);
    return box;
}

export function viewerPath(id) {
    return "/tournament.html?id=" + id;
}

export function linkField(title, path) {
    const group = element("div", "field");
    const line = element("div", "actions");
    const input = element("input");
    input.readOnly = true;
    input.value = new URL(path, location.origin).href;
    input.setAttribute("aria-label", title);
    input.onclick = () => input.select();
    const copy = element("button", "square secondary");
    copy.setAttribute("aria-label", "Копировать " + title.toLowerCase());
    copy.append(icon("copy"));
    const note = element("small");
    note.setAttribute("role", "status");
    copy.onclick = async () => {
        input.select();
        try {
            await navigator.clipboard.writeText(input.value);
            note.textContent = "Ссылка скопирована";
        } catch {
            note.textContent = "Скопируйте выделенную ссылку вручную";
        }
    };
    line.append(input, copy);
    group.append(element("strong", "", title), line, note);
    return group;
}
