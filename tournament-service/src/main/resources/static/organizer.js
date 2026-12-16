import {api, request, element, icon, dialog, linkField, viewerPath, showInfo, showError} from "./ui.js";
import {tournamentForm} from "./tournament-form.js";
import {renderMatches} from "./matches.js";

const link = location.hash.match(/^#([0-9]+)\/([a-f0-9-]{36})$/);
const id = link?.[1];
const token = link?.[2];
const path = api + "/" + id;
const get = selector => document.querySelector(selector);
const addForm = get("#add-team");
let tournament;
let busy = false;

window.addEventListener("hashchange", () => location.reload());

async function refresh() {
    if (!link) throw new Error("Проверьте ссылку организатора.");
    tournament = (await request(path + "/organizer", {token})).body;
    const draft = tournament.status === "DRAFT";
    const teams = (await request(path + "/teams")).body;
    const matches = draft ? [] : (await request(path + "/bracket")).body;
    showInfo(tournament);
    get("#edit").hidden = !draft;
    get("#setup").hidden = !draft;
    get("#games").hidden = draft;
    get("#public").href = viewerPath(id);
    get("#tools").hidden = get("#dashboard").hidden = false;
    if (draft) {
        const size = teams.length;
        const goal = [4, 8, 16].find(n => n >= size);
        get("#teams").replaceChildren(...teams.map(teamRow));
        get("#count").textContent = "Команды · " + size + " / 16";
        addForm.hidden = size >= 16;
        get("#draw").disabled = size !== goal;
        get("#hint").textContent = size === goal
            ? "Состав готов. Система случайно распределит команды по парам."
            : "Для жеребьёвки нужно 4, 8 или 16 команд. До ближайшего размера осталось " + (goal - size) + ".";
    } else {
        get("#reset").hidden = tournament.status !== "IN_PROGRESS" || matches.some(m => m.status === "FINISHED");
        renderMatches(teams, matches, enterScore);
    }
}

async function change(route, method, data) {
    if (busy) throw new Error("Дождитесь завершения операции.");
    busy = true;
    showError("");
    get("#dashboard").inert = true;
    try {
        await request(path + route, {method, data, token});
        if (route === "" && method === "DELETE") {
            location.replace("/");
        } else {
            await refresh().catch(() => showError("Данные сохранены. Обновите страницу для просмотра."));
        }
    } finally {
        busy = false;
        get("#dashboard").inert = false;
    }
}

function teamRow(team) {
    const row = element("li");
    const name = element("strong", "", team.name);
    const actions = element("div", "actions");
    const route = "/teams/" + team.id;
    const edit = element("button", "square");
    edit.setAttribute("aria-label", "Переименовать " + team.name);
    edit.append(icon("edit"));
    edit.onclick = () => {
        const input = element("input");
        input.value = team.name;
        input.required = true;
        input.setAttribute("aria-label", "Новое название команды");
        submitDialog("Переименовать команду", [input], "Сохранить",
            () => change(route, "PUT", {name: input.value}));
        input.select();
    };
    const remove = element("button", "square danger");
    remove.setAttribute("aria-label", "Удалить " + team.name);
    remove.append(icon("delete"));
    remove.onclick = () => {
        if (confirm("Удалить команду «" + team.name + "»?")) run(route, "DELETE");
    };
    actions.append(edit, remove);
    row.append(name, actions);
    return row;
}

function submitDialog(title, fields, action, save) {
    const box = dialog(title);
    const form = element("form", "entry");
    const error = element("div", "error");
    error.setAttribute("role", "alert");
    const submit = element("button", "button", action);
    form.append(...fields, error, submit);
    form.onsubmit = async event => {
        event.preventDefault();
        submit.disabled = true;
        try {
            await save();
            box.close();
        } catch (failure) {
            error.textContent = failure.message;
            submit.disabled = false;
        }
    };
    box.append(form);
    box.showModal();
    form.querySelector("input").focus();
}

function enterScore(match, names) {
    const inputs = [];
    const labels = [match.firstTeamId, match.secondTeamId].map(teamId => {
        const row = element("label", "score-input");
        const input = element("input");
        Object.assign(input, {type: "number", min: "0", max: "2147483647", step: "1", required: true});
        inputs.push(input);
        row.append(element("strong", "", names.get(teamId)), input);
        return row;
    });
    submitDialog("Счёт матча", [...labels, element("p", "", "Изменить результат после записи нельзя.")],
        "Записать результат", () => {
            const [firstTeamScore, secondTeamScore] = inputs.map(input => input.valueAsNumber);
            if (firstTeamScore === secondTeamScore) throw new Error("Ничья недопустима.");
            return change("/matches/" + match.id + "/result", "POST", {firstTeamScore, secondTeamScore});
        });
}

function run(route, method) {
    change(route, method).catch(error => showError(error.message));
}

addForm.onsubmit = async event => {
    event.preventDefault();
    const input = addForm.elements.name;
    if (!input.value.trim()) return showError("Введите название команды.");
    try {
        await change("/teams", "POST", {name: input.value});
        addForm.reset();
        input.focus();
    } catch (error) {
        showError(error.message);
    }
};
get("#edit").onclick = () => tournamentForm(tournament, data => change("", "PUT", data));
get("#share").onclick = () => {
    const box = dialog("Поделиться турниром");
    box.append(linkField("Ссылка для зрителей", viewerPath(id)));
    box.showModal();
};
get("#draw").onclick = () => run("/bracket", "POST");
get("#reset").onclick = () => {
    if (confirm("Сбросить сетку? Состав команд сохранится.")) run("/bracket", "DELETE");
};
get("#delete").onclick = () => {
    if (confirm("Удалить турнир «" + tournament.name + "» со всеми командами и результатами?")) run("", "DELETE");
};

refresh().catch(error => {
    get("h1").textContent = "Не удалось открыть турнир";
    showError(error.message);
});
