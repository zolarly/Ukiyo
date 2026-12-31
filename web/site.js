const menu = document.querySelector('.menu');
const nav = document.querySelector('#navigation');
const dialog = document.querySelector('dialog');
const scan = document.querySelector('.scan');
const modes = document.querySelectorAll('.switch button');

function showMenu(open) {
  menu.setAttribute('aria-expanded', String(open));
  nav.classList.toggle('open', open);
}
menu.addEventListener('click', () => {
  const open = !nav.classList.contains('open');
  showMenu(open);
  if (open) nav.querySelector('a').focus({preventScroll: true});
});
document.addEventListener('click', event => {
  if (!menu.contains(event.target)) showMenu(false);
});
document.addEventListener('focusin', event => {
  if (!event.target.closest('.topbar')) showMenu(false);
});
document.addEventListener('keydown', event => {
  if (event.key === 'Escape' && nav.classList.contains('open')) {
    showMenu(false);
    menu.focus();
  }
});

function selectMode(button) {
  for (const item of modes) {
    const selected = item === button;
    item.setAttribute('aria-pressed', String(selected));
    document.getElementById(item.getAttribute('aria-controls')).hidden = !selected;
  }
  document.querySelector('.journey').classList.toggle('receiving', button === modes[1]);
}
modes.forEach(button => button.addEventListener('click', () => selectMode(button)));
selectMode(modes[0]);

const install = document.querySelector('#install');
function openInstructions() {
  install.open = true;
  install.querySelector('summary').focus({preventScroll: true});
}
document.querySelector('.install').addEventListener('click', openInstructions);
if (location.hash === '#install') openInstructions();

if (typeof dialog.showModal === 'function') {
  scan.addEventListener('click', () => dialog.showModal());
  dialog.addEventListener('click', event => {
    if (event.target !== dialog) return;
    const box = dialog.getBoundingClientRect();
    if (event.clientX < box.left || event.clientX > box.right ||
        event.clientY < box.top || event.clientY > box.bottom) dialog.close();
  });
  document.documentElement.classList.add('qr-ready');
}
document.documentElement.classList.add('interactive');
