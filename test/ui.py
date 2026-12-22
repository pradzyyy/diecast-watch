import json,time,sys
from playwright.sync_api import sync_playwright
import urllib.parse
cs=['#d8341c','#1d62c9','#f2b705','#1a9a6c','#20242e','#8a3fc0']
def im(c): return "data:image/svg+xml,"+urllib.parse.quote(f"<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'><rect x='18' y='6' width='64' height='88' rx='4' fill='#2b7fd0'/><path d='M22 62l6-10 12-3 10-8h16l9 10 5 3v9z' fill='{c}'/><circle cx='34' cy='64' r='6'/><circle cx='68' cy='64' r='6'/></svg>")
N=['Hot Wheels Kei Swap Die Cast Car','Matchbox Bucket Tipper Die Cast Car','Hot Wheels Custom 66 Toronado Die Cast Car','Hot Wheels Ford F-150 Lightning Supertruck Die Cast Car','Hot Wheels Bone Shaker Die Cast Car','Matchbox Mbx Field Car Convertible Die Cast Car','Hot Wheels Mega Hauler With Storage']
now=time.time()*1000
cars=[dict(id=str(i),name=N[i%7],brand='Hot Wheels' if N[i%7][0]=='H' else 'Matchbox',s=i%3,title=N[i%7].replace('Hot Wheels ','').replace('Matchbox ','').replace(' Die Cast Car','').replace('Mbx ',''),price=[179,179,1299][i%3],img=im(cs[i%6]),store=['Blinkit','Zepto','BigBasket'][i%3],key=N[i%7],good=any(w in N[i%7] for w in('Ford','Toronado')),since=now-i*4e6,fresh=i<4,alerted=i<3,link='') for i in range(30)]
st=dict(frost=True,fav='',goodView=False,goodAlerts=False,on=True,busy=False,doing='',last=now-3e5,bytes='11 MB',minutes=15,area='',version='3.0',update=False,battery=False,maker='Xiaomi',brands=[True,True,True],cars=cars,stores=[dict(name=n,key=n,use=True,count=c,checked=1 if c else 0,problem=p) for n,c,p in [('Blinkit',35,''),('Zepto',36,''),('Instamart',0,'Log in to this store'),('BigBasket',7,''),('Flipkart Minutes',1,'')]])
with sync_playwright() as p:
    b=p.chromium.launch()
    for sch in('light','dark'):
        g=b.new_page(viewport=dict(width=393,height=852),color_scheme=sch,device_scale_factor=1.5,has_touch=True);er=[];g.on('pageerror',lambda e:er.append(str(e)))
        def init(s): return "window.App=new Proxy({},{get:(t,k)=>k=='state'?()=>%s:()=>{}});"%json.dumps(json.dumps(s))
        g.add_init_script(init(st));g.goto('file:///home/claude/app/assets/ui.html');g.evaluate('insets(30,20)');g.wait_for_timeout(600)
        g.screenshot(path=f'shots/{sch}0.png');g.evaluate("$('p0').scrollTop=620");g.wait_for_timeout(300);g.screenshot(path=f'shots/{sch}1.png')
        g.evaluate("sheet(view[0])");g.wait_for_timeout(800);g.screenshot(path=f'shots/{sch}2.png');assert g.evaluate("back()")
        for t in(1,2):
            g.wait_for_timeout(500);g.evaluate(f"go({t})");g.wait_for_timeout(600);g.screenshot(path=f'shots/{sch}{t+2}.png')
        g.evaluate("go(0);$('osort').click()");g.wait_for_timeout(600);g.screenshot(path=f'shots/{sch}6.png');g.evaluate("$('sheet').querySelectorAll('.pick')[1].click()");g.wait_for_timeout(500);ps=g.evaluate('view.map(c=>c.price)');assert ps==sorted(ps),ps;g.evaluate("const o=JSON.parse(A.state());o.goodView=true;draw(JSON.stringify(o));$('p0').scrollTop=0");g.wait_for_timeout(600);g.screenshot(path=f'shots/{sch}5.png')
        print(sch,g.evaluate('S.cars.length'),g.evaluate('view.length'),er,g.evaluate("[innerWidth,document.documentElement.scrollWidth]"))
from PIL import Image
for s in('light','dark'):
    ims=[Image.open(f'shots/{s}{i}.png').resize((393,852)) for i in range(7)];o=Image.new('RGB',(7*403,852),'#888');[o.paste(m,(i*403,0)) for i,m in enumerate(ims)];o.save(f'shots/{s}.png')
