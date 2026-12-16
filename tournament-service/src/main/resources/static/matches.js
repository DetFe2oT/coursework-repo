import {element} from "./ui.js";

function matchCard(match, names, onScore) {
    const ready = match.status === "READY" && onScore;
    const game = element(ready ? "button" : "div", "game");
    if (ready) game.onclick = () => onScore(match, names);
    for (const side of ["first", "second"]) {
        const team = match[side + "TeamId"];
        const score = match[side + "TeamScore"];
        const line = element("div", "side" + (team && team === match.winnerId ? " won" : ""));
        const label = element("span", "", names.get(team) ?? "Ожидание");
        if (team) {
            line.dataset.team = team;
            label.title = label.textContent;
        } else {
            line.classList.add("waiting");
        }
        line.append(label, element("strong", "", score ?? "–"));
        game.append(line);
    }
    if (ready) game.append(element("span", "record", "Ввести счёт"));
    return game;
}

function teamFilter(teams, grid, selected) {
    const select = element("select");
    select.setAttribute("aria-label", "Выделить путь команды");
    select.add(new Option("Все команды", ""));
    for (const team of teams) select.add(new Option(team.name, team.id));
    select.value = selected;
    select.onchange = () => {
        for (const side of grid.querySelectorAll(".side")) {
            side.classList.toggle("selected", side.dataset.team === select.value);
        }
    };
    select.onchange();
    return select;
}

export function renderMatches(teams, matches, onScore) {
    const names = new Map(teams.map(team => [team.id, team.name]));
    const container = document.querySelector("#matches");
    const selected = container.querySelector("select")?.value || "";
    const scroll = container.querySelector(".bracket")?.scrollLeft || 0;
    container.replaceChildren();
    if (!matches.length) {
        container.append(element("p", "panel", "После жеребьёвки здесь появятся пары первого раунда."));
        return;
    }
    const final = matches.find(match => match.nextMatchId === null);
    if (final?.winnerId) {
        const champion = element("div", "champion");
        champion.append(element("span", "", "Чемпион турнира"), element("h2", "", names.get(final.winnerId)));
        container.append(champion);
    }
    const grid = element("div", "bracket");
    grid.tabIndex = 0;
    const rounds = new Map();
    for (const match of matches) {
        const number = match.roundNumber;
        if (!rounds.has(number)) {
            const round = element("section", "round");
            const title = ["Финал", "Полуфиналы", "Четвертьфиналы", "1/8 финала"][final.roundNumber - number];
            round.append(element("h3", "", title));
            rounds.set(number, round);
            grid.append(round);
        }
        const slot = element("div", "slot");
        slot.append(matchCard(match, names, onScore));
        rounds.get(number).append(slot);
    }
    container.append(teamFilter(teams, grid, selected), grid);
    grid.scrollLeft = scroll;
}
