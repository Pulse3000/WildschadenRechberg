const fs = require('fs');
const js = fs.readFileSync('site.js', 'utf8');
const strings = js.match(/"([^"]{5,})"/g) || [];
// remove exact duplicates
const unique = [...new Set(strings)];
const list = unique.map(s => s.replace(/"/g, '')).filter(s => s.includes(' '));
fs.writeFileSync('strings.txt', list.join('\n'));
console.log('Saved strings.txt, length: ' + list.length);
