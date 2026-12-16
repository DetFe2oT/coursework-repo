import {dialog, element, linkField, viewerPath} from "./ui.js";

export function tournamentForm(tournament, onSave) {
    const box = dialog(tournament ? "Изменить турнир" : "Новый турнир");
    const form = element("form");
    const fields = [
        ["name", "Название", "Например, Зимний кубок"],
        ["discipline", "Дисциплина", "Например, CS2 или волейбол"],
        ["tournamentDate", "Дата проведения", ""]
    ];
    for (const [name, title, placeholder] of fields) {
        const label = element("label", "field", title);
        const input = element("input");
        input.type = name === "tournamentDate" ? "date" : "text";
        input.name = name;
        input.value = tournament?.[name] || "";
        input.placeholder = placeholder;
        input.required = true;
        input.oninput = () => input.setCustomValidity("");
        label.append(input);
        form.append(label);
    }
    const error = element("div", "error");
    error.setAttribute("role", "alert");
    const save = element("button", "button", tournament ? "Сохранить" : "Создать турнир");
    form.append(error, save);
    form.onsubmit = async event => {
        event.preventDefault();
        const data = Object.fromEntries(new FormData(form));
        for (const [name] of fields) {
            if (!data[name].trim()) {
                form.elements[name].setCustomValidity("Заполните поле");
                form.reportValidity();
                return;
            }
        }
        save.disabled = true;
        try {
            await onSave(data);
            box.close();
        } catch (failure) {
            error.textContent = failure.message;
            save.disabled = false;
        }
    };
    box.append(form);
    box.showModal();
    form.elements.name.focus();
}

export function showLinks(id, organizerPath) {
    const box = dialog("Турнир создан");
    const open = element("a", "button", "Управлять турниром");
    open.href = organizerPath;
    box.append(element("p", "", "Сохраните закрытую ссылку. Она даёт право изменять и удалять турнир."),
        linkField("Ссылка организатора", organizerPath),
        linkField("Ссылка для зрителей", viewerPath(id)), open);
    box.showModal();
}
