// Draws the product panels of the README from real app screens: node tools/showcase.mjs <folder with fonts> <folder with screens> [panel…]
// The screens come from tools/render (StreamCore with this companion) and tools/render/own (this app). Needs Playwright with Chromium.
import {createRequire} from 'node:module'
import {execFileSync} from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
const {chromium}=createRequire(import.meta.url)('playwright')
const [fonts,screens,...only]=process.argv.slice(2),out=path.resolve(import.meta.dirname,'../docs/images/showcase')
const data=(f,t)=>`data:${t};base64,${fs.readFileSync(f).toString('base64')}`
const font=(n,w)=>`@font-face{font-family:Showcase;font-weight:${w};src:url(${data(path.join(fonts,'@fontsource',n,'files',`${n}-latin-${w}-normal.woff2`),'font/woff2')})}`
const logo=data(path.resolve(import.meta.dirname,'../app/src/main/res/drawable-nodpi/streamcore_brand.webp'),'image/webp')
const panels={
 hero:{size:[1600,900],glow:['#0d7a55','#4b2fb0'],phones:['birthday','film','own-dashboard'],
  en:['From file<br>name to<br>film.','Posters, ratings, cast, film series, lists and trailers for StreamCore.',['Optional','Your choice','No tracking']]},
 film:{glow:['#b3541e','#4b2fb0'],phones:['alone','film'],
  en:['Works alone.<br>Shines together.','Left: StreamCore with only your provider. Right: the same film with the Metadata Companion.']},
 order:{glow:['#1c5f8f','#b85a86'],phones:['time-year','time-story'],
  en:['The whole story.<br>In the right order.','79 well-known series by the timeline of the story. Every other film series by year.']},
 books:{glow:['#8a5a1e','#5a2f6e'],phones:['writers','writer'],
  en:['From book<br>to film.','Choose a writer and see every film and series made from their work. And which ones you already have.']},
 birthday:{glow:['#a33a4a','#b0672f'],phones:['birthday-lists','birthday'],
  en:['Out on this<br>very day.','Films that turn exactly 10, 25 or 50 today. Tomorrow the list is a different one.']},
 trailers:{glow:['#0f7f94','#1f3f7a'],phones:['own-trailers','own-trailers2'],
  en:['Trailers.<br>On your terms.','Every source is off until you switch it on. The search stays on your device.']},
 privacy:{glow:['#0d7a55','#23305e'],phones:['own-together','own-token'],
  en:['You decide<br>what it may<br>look up.','One page, one switch per source. Your own token stays encrypted on your device.']},
 demo:{glow:['#5b3fd0','#0f7f94'],phones:['own-welcome','movies'],
  en:['No token?<br>Try it anyway.','49 films and 15 series with artwork, cast and lists. All inside the app, without internet.']},
 cast:{glow:['#7a2a3c','#4b2fb0'],phones:['cast','person'],
  en:['“Where do<br>I know them<br>from?”','Photos of the cast and crew. Tap one for all their work, and see what you already have.']},
 subtitles:{glow:['#8a5a1e','#23305e'],phones:['subtitles','own-subtitles-new'],
  en:['Your language.<br>Even when the<br>stream has none.','Three sources, each with its own switch. They see a title, never your stream.']},
 start:{glow:['#0d7a55','#1f3f7a'],phones:['own-welcome','own-dashboard'],
  en:['Pair once.<br>Enjoy every<br>evening.','A few short steps, and one page that shows what is ready.']},
 ratings:{glow:['#b0672f','#23305e'],phones:['rating-film','rating-order'],
  en:['The score<br>you trust,<br>on top.','More than one source? Put your favourite first. The next one fills the gaps.']},
 lists:{glow:['#b0672f','#5a2f6e'],phones:['lists','discover'],
  en:['What shall<br>we watch<br>tonight?','Trending, new, by genre or by streaming service. With what you already have.']},
 calendar:{glow:['#3a4fae','#0d7a55'],phones:['serie-weekly','calendar'],
  en:['When is the<br>next episode?','Every season with its dates. What you have, what is missing, and what is coming.']},
}
const phone=(name,i,n,h)=>{const mid=(n-1)/2,side=n===3?Math.abs(i-mid):0,w=h*411/891
 return `<div class="phone" style="width:${w}px;height:${h}px;z-index:${10-side};transform:translateY(${n===2?(i?34:-34):side?46:0}px) scale(${side?.86:1});margin:0 ${n===3?-w*.045:16}px"><img src="${data(path.join(screens,name+'.png'),'image/png')}"></div>`}
const page=(p,lang)=>{const [W,H]=p.size??[1600,800],[title,text,chips]=p[lang],h=H*(p.size?.82:p.phones.length===3?.82:.84)
 return `<!doctype html><style>${font('inter',400)}${font('inter',800)}
*{box-sizing:border-box;margin:0}body{width:${W}px;height:${H}px;overflow:hidden;font-family:Showcase;color:#fff;background:radial-gradient(900px 700px at 78% 30%,${p.glow[0]}cc,transparent 70%),radial-gradient(800px 700px at 40% 110%,${p.glow[1]}aa,transparent 70%),#08080f}
main{display:flex;height:100%;align-items:center;padding-left:86px}section{width:${p.phones.length===3?520:640}px;flex:none;position:relative;z-index:20}
h1{font-weight:800;font-size:${p.phones.length===3?68:76}px;line-height:1.04;letter-spacing:-.035em}p{font-size:29px;line-height:1.42;color:#d5d6e6;margin-top:28px}
.chips{display:flex;gap:12px;margin-top:34px}.chips span{border:1.5px solid #ffffff44;background:#ffffff14;border-radius:99px;padding:11px 20px;font-size:21px;white-space:nowrap}
.logo{width:92px;border-radius:22px;margin-bottom:30px;display:block}.stage{flex:1;display:flex;justify-content:center;align-items:center}
.phone{flex:none;border-radius:44px;padding:9px;background:linear-gradient(145deg,#5b5c70,#17171f 40%,#2d2e3b);box-shadow:0 40px 90px #000c,0 0 0 1px #ffffff1c}.phone img{width:100%;height:100%;object-fit:cover;object-position:top;border-radius:36px;display:block}
</style><main><section>${p.size?`<img class="logo" src="${logo}">`:''}<h1>${title}</h1><p>${text}</p>${chips?`<div class="chips">${chips.map(c=>`<span>${c}</span>`).join('')}</div>`:''}</section><div class="stage">${p.phones.map((n,i)=>phone(n,i,p.phones.length,h)).join('')}</div></main>`}
const browser=await chromium.launch()
await Promise.all(Object.entries(panels).filter(([k])=>!only.length||only.includes(k)).flatMap(([k,p])=>['en'].map(async lang=>{
 const [width,height]=p.size??[1600,800],tab=await browser.newPage({viewport:{width,height}}),dir=out,png=path.join(dir,k+'.png')
 fs.mkdirSync(dir,{recursive:true});await tab.setContent(page(p,lang));await tab.evaluate(()=>document.fonts.ready);await tab.screenshot({path:png});await tab.close()
 execFileSync('python3',['-c','import sys;from PIL import Image;Image.open(sys.argv[1]).convert("RGB").save(sys.argv[1][:-3]+"webp",quality=86,method=6)',png]);fs.unlinkSync(png)
})))
await browser.close()
