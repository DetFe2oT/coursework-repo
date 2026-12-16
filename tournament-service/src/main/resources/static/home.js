import {api, request, element, badge, dateLabel, icon, viewerPath} from "./ui.js";
import {tournamentForm, showLinks} from "./tournament-form.js";

const list = document.querySelector("#list");
const query = document.querySelector("#query");
const filters = document.querySelectorAll("[data-status]");
let tournaments = [];
let status = "";

function card(tournament) {
    const link = element("a", "panel card");
    link.href = viewerPath(tournament.id);
    const top = element("div", "row");
    top.append(element("strong", "discipline", tournament.discipline), badge(tournament.status));
    const bottom = element("div", "row");
    bottom.append(dateLabel(tournament.tournamentDate), icon("arrow"));
    link.append(top, element("h2", "", tournament.name), bottom);
    return link;
}

function render() {
    const text = query.value.trim().toLowerCase();
    const results = tournaments.filter(t => (!status || t.status === status)
        && (t.name + " " + t.discipline).toLowerCase().includes(text));
    list.replaceChildren(...results.map(card));
    if (results.length) return;

    const empty = element("div", "empty");
    empty.append(icon("tree"), element("h2", "", tournaments.length ? "Ничего не найдено" : "Турниров пока нет"));
    if (tournaments.length) {
        const clear = element("button", "plain", "Сбросить фильтры");
        clear.onclick = () => {
            query.value = "";
            filters[0].click();
        };
        empty.append(clear);
    } else {
        const start = element("button", "plain", "Создать первый турнир");
        start.onclick = create;
        empty.append(element("p", "", "Здесь появятся созданные турниры и их результаты."), start);
    }
    list.append(empty);
}

async function load() {
    try {
        tournaments = (await request(api)).body;
        render();
    } catch (error) {
        const retry = element("button", "plain", "Повторить");
        retry.onclick = load;
        const message = element("div", "empty", error.message);
        message.append(retry);
        list.replaceChildren(message);
    }
}

for (const filter of filters) {
    filter.onclick = () => {
        status = filter.dataset.status;
        for (const other of filters) other.setAttribute("aria-pressed", other === filter);
        render();
    };
}
query.oninput = render;
function create() {
    tournamentForm(null, async data => {
        const {body, headers} = await request(api, {method: "POST", data});
        query.value = "";
        filters[0].click();
        showLinks(body.id, headers.get("X-Organizer-Link"));
        load();
    });
}
document.querySelector("#create").onclick = create;
document.querySelector("#guide").onclick = () => document.querySelector("#help").showModal();
window.addEventListener("pageshow", load);
