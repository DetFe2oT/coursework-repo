import {element} from "./ui.js";

export function renderMatches(teams, matches, onScore) {
    const names = new Map(teams.map(team => [team.id, team.name]));
    const container = document.querySelector("#matches");
    container.replaceChildren();
    for (const match of matches) {
        const ready = match.status === "READY" && onScore;
        const game = element(ready ? "button" : "div", "game");
        if (ready) game.onclick = () => onScore(match, names);
        for (const side of ["first", "second"]) {
            const team = match[side + "TeamId"];
            const score = match[side + "TeamScore"];
            const line = element("div", "side" + (team && team === match.winnerId ? " won" : ""));
            line.append(element("span", "", names.get(team) ?? "Ожидание"),
                element("strong", "", score ?? "–"));
            game.append(line);
        }
        if (ready) game.append(element("span", "record", "Ввести счёт"));
        container.append(game);
    }
}
