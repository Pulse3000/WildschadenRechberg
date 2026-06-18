const fs = require('fs');

async function scrape() {
  const css = await fetch('https://wildschaden-rechberg.vercel.app/assets/index-Cy4gjGMX.css').then(r => r.text());
  fs.writeFileSync('site.css', css);
  
  const js = await fetch('https://wildschaden-rechberg.vercel.app/assets/index-DH4DJDzJ.js').then(r => r.text());
  fs.writeFileSync('site.js', js.substring(0, 500000)); // up to 500kb
  console.log('Saved site.css and site.js');
}
scrape();
