// Delete confirmation: the row button fills the dialog, the dialog posts the delete.
const dialog = document.getElementById("delete-dialog");
if (dialog) {
  const form = document.getElementById("delete-form");
  document.querySelectorAll("[data-delete-url]").forEach((button) => {
    button.addEventListener("click", () => {
      form.action = button.dataset.deleteUrl;
      dialog.querySelector("[data-delete-name]").textContent = button.dataset.deleteName;
      dialog.showModal();
    });
  });
  dialog.querySelector("[data-close]").addEventListener("click", () => dialog.close());
}
document.querySelectorAll("[data-toast]").forEach((toast) => setTimeout(() => toast.remove(), 5000));
