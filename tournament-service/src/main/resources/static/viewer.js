import {api, request, element, showInfo, showError} from "./ui.js";
import {renderMatches} from "./matches.js";

const id = new URLSearchParams(location.search).get("id");
const button = document.querySelector("#refresh");

async function refresh() {
    button.disabled = true;
    showError("");
    try {
        if (!/^\d+$/.test(id)) throw new Error("Проверьте ссылку на турнир.");
        const path = api + "/" + id;
        const [tournament, teams, matches] = await Promise.all([
            request(path), request(path + "/teams"), request(path + "/bracket")
        ]);
        showInfo(tournament.body);
        renderMatches(teams.body, matches.body);
        const list = document.querySelector("#teams");
        list.replaceChildren(...teams.body.map(team => element("li", "", team.name)));
        if (!teams.body.length) list.textContent = "Команд пока нет.";
        document.querySelector("#participants").hidden = matches.body.length > 0;
    } catch (error) {
        showError(error.message);
    } finally {
        button.disabled = false;
    }
}

button.onclick = refresh;
window.addEventListener("pageshow", refresh);
