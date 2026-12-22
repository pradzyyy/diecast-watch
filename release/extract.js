async (store) => {
  const sleep = ms => new Promise(r => setTimeout(r, ms));
  const uniq = (el, sel, key) => new Set([...el.querySelectorAll(sel)].map(key)).size;
  const pid = a => new URL(a.href, location.href).searchParams.get('pid');
  const cards = {
    blinkit: () => [...document.querySelectorAll('div[role="button"][id]')].filter(e => /^\d+$/.test(e.id))
      .map(el => ({ el, id: el.id })),
    zepto: () => [...document.querySelectorAll('a[href*="/pvid/"]')]
      .map(el => ({ el, id: el.href.split('/pvid/')[1].split(/[/?]/)[0], url: el.href })),
    bigbasket: () => [...document.querySelectorAll('a[href*="/pd/"]')]
      .map(a => ({ el: a.closest('li') || a.parentElement, id: a.href.match(/\/pd\/(\d+)/)?.[1], url: a.href })),
    flipkart: () => [...document.querySelectorAll('a[href*="pid="]')].map(a => {
      let c = a;
      while (c.parentElement && uniq(c.parentElement, 'a[href*="pid="]', pid) === 1) c = c.parentElement;
      return { el: c, id: pid(a), url: a.href };
    }),
    instamart: () => {
      const sel = '[data-testid="buttonpair-add"],[aria-label*="add item" i],[aria-label*="notify" i]';
      const btns = [...document.querySelectorAll(sel)].filter(b => !b.querySelector(sel));
      return btns.map(b => {
        let c = b;
        for (let i = 0; i < 12 && c.parentElement; i++) {
          // a card has its own price and photo; going further would pick up the name of the card next door
          if (/(^|\n)₹?\s*\d[\d,]*(\.\d+)?\s*(\n|$)/.test(c.innerText) && (c.querySelector('img') || /hot ?wheels|majorette|matchbox/i.test(c.innerText))) break;
          if ([...c.parentElement.querySelectorAll(sel)].filter(x => !x.querySelector(sel)).length > 1) break;
          c = c.parentElement;
        }
        // the page keeps each product's ID in its own data; it makes the link to that exact car
        let f = b[Object.keys(b).find(k => /^__react(InternalInstance|Fiber)/.test(k))], pid = null, stock = null;
        for (let i = 0; i < 25 && f && !pid; i++, f = f.return) {
          const p = f.memoizedProps || {};
          for (const o of [p.item, p.data, p.product]) if (!pid && o && /^[A-Z0-9]{8,14}$/.test(o.productId || '')) {
            pid = o.productId;
            const says = v => { if (!v) return null; const f = []; for (const x of [v, v.inventory || {}, v.slotInfo || {}]) { for (const k of ['inStock', 'isAvail']) if (typeof x[k] === 'boolean') f.push(x[k]); for (const k of ['soldOut', 'isSoldOut', 'outOfStock']) if (typeof x[k] === 'boolean') f.push(!x[k]); } return f.length ? f.every(x => x) : null; };
            const v = Array.isArray(o.variations) ? o.variations.map(says).filter(x => x !== null) : [];
            stock = says(o) === false ? false : v.length ? v.some(x => x) : says(o);
          }
        }
        return { el: c, id: null, pid, stock, add: !/notify|sold ?out|out of stock/i.test((b.getAttribute('aria-label') || '') + ' ' + b.innerText) && b.getAttribute('aria-disabled') !== 'true' && !/sold ?out|out of stock|notify me|currently unavailable/i.test(c.innerText || '') };
      });
    },
  }[store];
  const found = {}, els = {};
  const photo = el => [...el.querySelectorAll('img')].map(i => i.currentSrc || i.src)
    .find(s => /^https/.test(s) && /cms\/product|product_variant|media\/uploads|flixcart\.com\/image|instamart|swiggy/i.test(s) && !/icon|eta-|\.svg/i.test(s));
  // the store's own stock flag is believed, unless it would mean that every single card is sold out
  const read = () => { const all = cards(), trust = all.some(c => c.stock) || all.length < 4; all.forEach(c => {
    if (trust && c.stock === false) c.add = false;
    const lines = (c.el.innerText || '').split('\n').map(s => s.trim()).filter(Boolean);
    const i = lines.findIndex(l => /^(hot ?wheels|majorette|matchbox)\b/i.test(l));
    if (i < 0) return;
    let name = lines[i];
    if (/^(hot ?wheels|majorette|matchbox)$/i.test(name)) name = name + ' ' + (lines[i + 1] || '');
    name = name.replace(/^hot ?wheels/i, 'Hot Wheels').replace(/^majorette/i, 'Majorette').replace(/^matchbox/i, 'Matchbox');
    if (/homelites|\bsticks\b|by cycle|safety match|pencil|pouch|bottle|\bbag\b|toy gun|t-?shirt|sticker/i.test(name)) return;
    const brand = /^hot/i.test(name) ? 'Hot Wheels' : /^maj/i.test(name) ? 'Majorette' : 'Matchbox';
    const money = (store === 'instamart' ? /^₹?\s*[\d,]+(\.\d+)?$/ : /^₹\s*[\d,]+(\.\d+)?$/);
    const nums = lines.filter(l => money.test(l)).slice(0, 2).map(l => parseFloat(l.replace(/[₹,\s]/g, '')));
    const id = c.id || name.toLowerCase();
    const inStock = c.add ?? lines.some(l => /^add$/i.test(l));
    els[id] = c.el;
    found[id] = { id, name, brand, price: nums.length ? Math.min(...nums) : null, inStock,
      img: photo(c.el) || found[id]?.img || null, url: c.url || (c.pid ? 'https://www.swiggy.com/stores/instamart/item/' + c.pid : null) };
  }); };
  const scrollers = () => [document.scrollingElement, ...[...document.querySelectorAll('div,main')]
    .filter(e => e.scrollHeight > e.clientHeight + 300 && /(auto|scroll)/.test(getComputedStyle(e).overflowY))];
  for (let i = 0; i < 20 && !cards().length; i++) await sleep(700);
  const total = cards().length;
  // Scroll until the list really ends, or until only other brands' toys keep coming. Stores load more a page at a time.
  const began = Date.now(); let last = -1, still = 0, got = 0, at = 0;
  while (still < 9 && Date.now() - began < 55000) {
    read();
    const s = scrollers(), end = s.every(e => e.scrollTop + e.clientHeight >= e.scrollHeight - 20);
    if (end) { s.forEach(e => e.scrollTop -= 900); await sleep(300); s.forEach(e => e.scrollTop = e.scrollHeight); }   // a nudge asks for the next page
    else s.forEach(e => e.scrollTop += 700);
    await sleep(550); read();
    const all = cards().length, mine = Object.keys(found).length, n = all + mine;
    still = n === last && end ? still + 1 : 0; last = n;
    if (mine > got) { got = mine; at = all; } else if (mine && all - at > 60) break;
  }
  for (const id of Object.keys(found).filter(k => !found[k].img && found[k].inStock).slice(0, 40)) {
    if (Date.now() - began > 72000) break;
    if (els[id]?.isConnected) { els[id].scrollIntoView({ block: 'center' }); await sleep(600); found[id].img = photo(els[id]) || null; }
  }
  return { total, items: Object.values(found) };
}
