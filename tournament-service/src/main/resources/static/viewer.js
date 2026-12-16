import {api, request, element, showInfo, showError} from "./ui.js";

const id = new URLSearchParams(location.search).get("id");
try {
    if (!/^\d+$/.test(id)) throw new Error("Проверьте ссылку на турнир.");
    const path = api + "/" + id;
    const [tournament, teams] = await Promise.all([request(path), request(path + "/teams")]);
    showInfo(tournament.body);
    const list = document.querySelector("#teams");
    list.replaceChildren(...teams.body.map(team => element("li", "", team.name)));
    if (!teams.body.length) list.textContent = "Команд пока нет.";
} catch (error) {
    showError(error.message);
}
