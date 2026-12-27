document.addEventListener('DOMContentLoaded', function () {
    if (typeof M !== 'undefined' && M.Tooltip) {
        M.Tooltip.init(document.querySelectorAll('.tooltipped'));
    }
});

function disableRootContainer() {
    let rootEl = document.querySelector("#root");
    rootEl.classList.remove("container");
    return false;
}
