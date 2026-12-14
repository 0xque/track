const theme=matchMedia("(prefers-color-scheme: light)");
function update(){
  document.documentElement.dataset.galleryTheme=theme.matches?"light":"dark";
}
update();
theme.addEventListener("change",update);
