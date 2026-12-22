import asyncio
from playwright.sync_api import sync_playwright
import glob,subprocess
ex=open('assets/extract.js').read()
def cards(f,items): return ''.join(f(i,*x) for i,x in enumerate(items))
IMG={'blinkit':'https://cdn.grofers.com/da/cms-assets/cms/product/%d.png','zepto':'https://cdn.zeptonow.com/cms/product_variant/%d.png','bigbasket':'https://www.bbassets.com/media/uploads/p/m/%d.jpg','flipkart':'https://rukminim2.flixcart.com/image/%d.png','instamart':'https://instamart-media-assets.swiggy.com/swiggy/image/upload/%d'}
P=[('Hot Wheels Kei Swap Die Cast Car',True),('Matchbox by Homelites',True),('Majorette Porsche 911',True),('Matchbox Bucket Tipper Die Cast Car',False),('Sten Hot Wheels Pencil Box',True)]
def b(i,n,s): return f'<div role=button id={100+i}><img src="{IMG["blinkit"]%i}"><div>13 MINS</div><div>{n}</div><div>1 unit</div><div>₹179</div><div>₹299</div><div>{"ADD" if s else "Out of stock"}</div></div>'
def z(i,n,s): return f'<a style=display:block href="/pn/x/pvid/id{i}?q=1"><img src="{IMG["zepto"]%i}"><div>{"ADD" if s else "Notify"}</div><div>₹179</div><div>{n}</div><div>4.7</div></a>'
def g(i,n,s): br=n.startswith('Hot Wheels') and 'Hot Wheels'; return f'<li><a href="/pd/{i}00/x/"><img src="{IMG["bigbasket"]%i}"></a><div>₹8 OFF</div><div>{br or ""}</div><div>{n[11:] if br else n}</div><div>₹159.00</div><div>₹167.00</div><button>{"Add" if s else "Notify Me"}</button></li>'
def f(i,n,s): return f'<div><div><a href="/p/x?pid=P{i}"><img src="{IMG["flipkart"]%i}"></a></div><a href="/p/x?pid=P{i}"><div>{n}</div></a><div>MRP</div><div>₹359</div><div>₹300</div><div>{"Add" if s else "Sold out"}</div><div>₹291</div></div>'
def m(i,n,s): return f'''<div class="_1fi7p"><div aria-hidden="true" data-testid="ITEM_CAROUSEL_ITEM_WIDGET_IMAGE_CONTAINER"><div><div role="button" aria-label="{"Add item to cart" if s else "Notify me"}" data-testid="{"buttonpair-add" if s else "x"}"><svg width=20 height=20></svg></div></div><img src="https://instamart-media-assets.swiggy.com/swiggy/image/upload/fl_lossy,f_auto,q_auto,w_304/NI_CATALOG/IMAGES/CIW/2026/12/18/{i}.png"></div><div><div aria-label="Delivery in 10 MINS"><div>10 MINS</div></div><div>{n}</div></div><div><div><div>1 Piece</div></div><div data-testid="offer-text">20% OFF <span></span></div><div><div><div>499</div><div>599</div></div></div></div></div>'''
exe=(glob.glob('/root/.cache/ms-playwright/chromium*/chrome-linux*/*chrom*')+glob.glob('/opt/**/chrome',recursive=True)+[None])[0]
with sync_playwright() as p:
    br=p.chromium.launch(**({'executable_path':exe} if exe else {})); pg=br.new_page(); pg.route('**/*',lambda r:r.fulfill(body='<html><body></body></html>',content_type='text/html') if r.request.resource_type=='document' else r.abort()); pg.goto('https://store.test/')
    for k,fn in dict(blinkit=b,zepto=z,bigbasket=g,flipkart=f,instamart=m).items():
        pg.evaluate("h=>document.body.innerHTML='<div>'+h+'</div>'",cards(fn,P))
        if k=='instamart': pg.evaluate("document.querySelectorAll('[role=button]').forEach((b,i)=>b['__reactInternalInstance$x']={memoizedProps:{},return:{memoizedProps:{item:{productId:'G38G2T0GM'+i}},return:null}})")
        r=pg.evaluate(f"([s])=>({ex})(s)",[k]); print(k,r['total'],[(i['name'],i['brand'],i['price'],i['inStock'],bool(i['img'])) for i in r['items']])
        assert sorted((i['brand'],i['inStock']) for i in r['items'])==[('Hot Wheels',True),('Majorette',True),('Matchbox',False)],k
        if k=='instamart': print([i['url'] for i in r['items']]); assert r['items'][0]['url']=='https://www.swiggy.com/stores/instamart/item/G38G2T0GM0' and r['items'][0]['id'].startswith('hot wheels')
    # sold-out cards: wording on the card, the store's own flag, and one with no button beside another brand's toy
    def case(html,js=''):
        pg.evaluate("h=>document.body.innerHTML='<div>'+h+'</div>'",html)
        if js: pg.evaluate(js)
        return {i['name']:i['inStock'] for i in pg.evaluate(f"([s])=>({ex})(s)",['instamart'])['items']}
    A,B,C='Majorette Street Cars - Porsche 718','Majorette Renault Master','Majorette Ford Puma'
    bare='<div class=x>'+m(1,A,True).replace('role="button"','').replace('data-testid="buttonpair-add"','').replace('aria-label="Add item to cart"','')+'</div>'
    assert case(m(0,A,True).replace('<div>1 Piece</div>','<div>1 Piece</div><div>Sold Out</div>')+m(1,B,True))=={A:False,B:True}
    flags="document.querySelectorAll('[role=button]').forEach((b,i)=>b['__reactFiber$x']={memoizedProps:{item:{productId:'G38G2T0GM'+i,variations:[{inventory:{inStock:%s}}]}},return:null})"
    assert case(m(0,A,True)+m(1,B,True)+m(2,C,True)+m(3,'Majorette X9 Truck',True),flags%'i!=0')=={A:False,B:True,C:True,'Majorette X9 Truck':True}
    assert all(case(m(0,A,True)+m(1,B,True)+m(2,C,True)+m(3,'Majorette X9 Truck',True),flags%'false').values())
    real=flags.replace("variations:","inStock:true,isAvail:%s,variations:")%('i!=0','true')
    assert case(m(0,A,True)+m(1,B,True)+m(2,C,True)+m(3,'Majorette X9 Truck',True),real)=={A:False,B:True,C:True,'Majorette X9 Truck':True}
    r=case(bare+m(2,'Frendo Racer Toy',True)); print(r); assert not r.get(A)
    print('reader ok')
