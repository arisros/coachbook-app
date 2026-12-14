// A text box with a list of names that sends an id: typing a name picks its id into the hidden field.
// A name that is not in the list leaves the id empty and blocks the form.
document.querySelectorAll("input[data-picker]").forEach((input) => {
  const list = document.getElementById(input.getAttribute("list"));
  const hidden = document.getElementById(input.dataset.picker);
  const sync = () => {
    const option = [...list.options].find((o) => o.value === input.value);
    hidden.value = option ? option.dataset.id : "";
    input.setCustomValidity(option || input.value === "" ? "" : "Pilih salah satu dari daftar");
  };
  input.addEventListener("input", sync);
  sync();
});
