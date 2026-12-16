from playwright.sync_api import sync_playwright
import base64,re
css=re.search(r"css='''(.*?)'''",open('mock.py').read(),re.S).group(1)+'.w img{position:absolute;width:100%;height:100%}'
def W(n,w,h,op,done,soon):
    ic='<i class=r></i>';ok='<i class="r o">✓</i>';im=base64.b64encode(open(f'sc{n}.png','rb').read()).decode()
    return f'<div class=w style="width:{w}px;height:{h}px"><img src="data:image/png;base64,{im}"><div class=c><div class=h><div><b>Heute</b><small>Mittwoch, 16. Dezember</small></div><u>+</u></div><div class=t>'+''.join(f'<div class=k>{ic}<span><b>{a}</b><small>{b}</small></span></div>' for a,b in op)+''.join(f'<div class="k d">{ok}<span>{a}</span></div>' for a in done)+'</div>'+('<div class=s><b>Demnächst</b>'+''.join(f'<p><span>{a}</span><em>{b}</em></p>' for a,b in soon)+'</div>' if soon else '')+'</div></div>'
S=[('Raid','Morgen'),('Joggen oder training','Morgen'),('Raid','Sonntag')];A=('Abfall','22:00');K=('Wäsche / Küche','')
b=W(1,313,544,[A,K],[],S)+W(2,313,544,[K],['Abfall'],S)+W(3,374,418,[],['Wäsche / Küche','Abfall'],S[:1]*0+[('Raid','Morgen'),('Raid','Sonntag')])+W(4,374,204,[A,K],[],[])
with sync_playwright() as p:
    g=p.chromium.launch().new_page(viewport={'width':1520,'height':592},device_scale_factor=1.3);g.set_content(f'<style>{css}</style>{b}');g.screenshot(path='w2.png')
