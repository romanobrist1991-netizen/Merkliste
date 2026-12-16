import random
def ridge(pts,rough,seed,step=5):
    r=random.Random(seed);p=[tuple(map(float,q)) for q in pts]
    while max(b[0]-a[0] for a,b in zip(p,p[1:]))>step:
        n=[]
        for a,b in zip(p,p[1:]):
            d=b[0]-a[0];n.append(a)
            if d>step:n.append(((a[0]+b[0])/2,(a[1]+b[1])/2+r.uniform(-1,1)*d*rough))
        p=n+[p[-1]]
    return p
def area(p,h=420):return 'M%.1f,%d'%(p[0][0],h)+''.join('L%.1f,%.1f'%q for q in p)+'L%.1f,%dZ'%(p[-1][0],h)
def at(p,x):
    for a,b in zip(p,p[1:]):
        if a[0]<=x<=b[0]:return a[1]+(b[1]-a[1])*(x-a[0])/(b[0]-a[0] or 1)
far=ridge([(-5,215),(40,188),(84,150),(112,108),(140,146),(170,170),(205,196),(250,186),(300,204),(345,176),(405,196)],.16,4)
# beleuchtete Flanke des grossen Bergs
i=min(range(len(far)),key=lambda k:far[k][1]);top=far[i]
right=[q for q in far if top[0]<=q[0]<=172]
r=random.Random(9);lit='M%.1f,%.1f'%top+''.join('L%.1f,%.1f'%q for q in right[1:])+'L150,186L138,170L141,160L126,150L128,138L117,128Z'
mid=ridge([(-5,232),(50,214),(95,232),(150,206),(190,226),(240,240),(290,216),(340,196),(370,214),(405,222)],.15,11)
near=ridge([(-5,236),(35,250),(80,247),(130,266),(200,272),(260,262),(310,246),(350,252),(405,238)],.07,5)
front=ridge([(-5,292),(60,300),(130,312),(210,316),(290,306),(350,294),(405,286)],.03,8)
def pine(x,y,h):
    w=h*.2;s='M%.1f,%.1f'%(x,y-h)
    L=[];R=[]
    for k in range(1,5):
        yy=y-h+h*.94*k/4;ww=w*k/4
        R+=[(x+ww,yy),(x+ww*.5,yy-h*.03)];L+=[(x-ww,yy),(x-ww*.5,yy-h*.03)]
    R[-1]=(x+w*.14,y-h*.06);L[-1]=(x-w*.14,y-h*.06)
    return s+''.join('L%.1f,%.1f'%q for q in R)+'L%.1f,%.1fL%.1f,%.1f'%(x+w*.14,y+4,x-w*.14,y+4)+''.join('L%.1f,%.1f'%q for q in reversed(L))+'Z'
r=random.Random(21);pines=''
for x in [4,15,25,38,50,66,83,97,300,314,327,338,350,361,372,384,396]:pines+=pine(x+r.uniform(-2,2),at(front,max(0,min(399,x)))+3,r.uniform(24,52)*(1 if x>340 or x<40 else .75))
small=''
for x in [128,139,147,262,271,283,206,214]:small+=pine(x,at(near,x)+2,r.uniform(11,17))
tx,ty=78,at(near,78)+4
tower='M%g,%gV%gH%gV%gH%gV%gH%gV%gH%gV%gH%gV%gH%gV%gH%gV%gZ'%(tx-8,ty,ty-34,tx-11,ty-46,tx-7,ty-42,tx-3,ty-46,tx+3,ty-42,tx+7,ty-46,tx+11,ty-34,tx+8,ty)
tower+='M%g,%gV%gL%g,%gL%g,%gV%gZ'%(tx+8,ty,ty-16,tx+17,ty-24,tx+26,ty-16,ty)
win='M%g,%gh4v7h-4zM%g,%gh3.4v4h-3.4z'%(tx-2,ty-29,tx+15.3,ty-13)
birds='M190,148q5,-5 8,0q4,-5 9,0M214,136q4,-4 6,0q3,-4 7,0M206,160q3,-3 5,0q3,-3 6,0'
cl=lambda x,y,w,h:'M%g,%gh%gq%g,0 %g,%gq0,%g %g,%gh%gq%g,0 %g,%gq0,%g %g,%gz'%(x,y,w,h/2,h/2,h/2,h/2,-h/2,h/2,-w,-h/2,-h/2,-h/2,-h/2,h/2,-h/2)
clouds=cl(230,150,90,7)+cl(262,162,110,6)+cl(20,172,60,5)+cl(310,128,60,5)
stars=[(30,30,1),(70,64,.8),(122,24,1.1),(168,52,.8),(210,22,.9),(262,44,1),(312,20,.8),(352,60,1),(380,30,.7),(236,70,.7),(144,82,.7)]
star=''.join('M%g,%ga%g,%g 0 1,0 %g,0a%g,%g 0 1,0 %g,0z'%(x-q,y,q,q,2*q,q,q,-2*q) for x,y,q in stars)
BG='#08191d'
N=[(0,'#0a2a33'),(.22,'#11505a'),(.4,'#3f9a98'),(.52,'#b9d9b8')]
D=[(0,'#0a2a33'),(.16,'#34486a'),(.3,'#b4606a'),(.42,'#ffa65c'),(.52,'#ffe2a0')]
def svg(inner=True):
    g=lambda i,s:'<linearGradient id="%s" x1="0" y1="0" x2="0" y2="1">%s</linearGradient>'%(i,''.join('<stop offset="%g" stop-color="%s"/>'%q for q in s))
    L=lambda i,a,b,y1,y2:'<linearGradient id="%s" gradientUnits="userSpaceOnUse" x1="0" y1="%d" x2="0" y2="%d"><stop stop-color="%s"/><stop offset="1" stop-color="%s"/></linearGradient>'%(i,y1,y2,a,b)
    return ('<svg class="scene" viewBox="0 0 400 420" preserveAspectRatio="xMidYMin slice" aria-hidden="true"><defs>'+g('gn',N)+g('gd',D)
    +L('m1','#3f8d90','#8fc4b0',110,220)+L('m2','#1f646b','#3b8a88',200,262)+L('m3','#10434b','#1b5a60',236,300)+L('m4','#0a272d',BG,285,345)
    +'<radialGradient id="gl"><stop stop-color="#fff0b8" stop-opacity=".95"/><stop offset=".3" stop-color="#ffd272" stop-opacity=".5"/><stop offset="1" stop-color="#ffb65c" stop-opacity="0"/></radialGradient></defs>'
    '<rect width="400" height="420" fill="url(#gn)"/><rect class="dawn" width="400" height="420" fill="url(#gd)"/><path class="stars" fill="#fff6dc" d="'+star+'"/>'
    '<g class="sun"><circle cx="292" cy="112" r="98" fill="url(#gl)"/><circle cx="292" cy="112" r="27" fill="#fff0bf"/></g>'
    '<path fill="#fff3d0" opacity=".28" d="'+clouds+'"/><path fill="none" stroke="#12343b" stroke-width="1.6" stroke-linecap="round" d="'+birds+'"/>'
    '<path fill="url(#m1)" d="'+area(far)+'"/><path class="dawn" fill="#e58a70" fill-opacity=".45" d="'+area(far)+'"/><path fill="#ffe7b4" opacity=".42" d="'+lit+'"/><path fill="url(#m2)" d="'+area(mid)+'"/>'
    '<path fill="#10434b" d="'+tower+small+'"/><path fill="#ffd272" d="'+win+'"/><path fill="url(#m3)" d="'+area(near)+'"/><path fill="url(#m4)" d="'+area(front)+'"/><path fill="#0a272d" d="'+pines+'"/></svg>')
def vec(dawn):
    X='xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"'
    def lin(st,y1,y2):return '<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="0" android:startY="%d" android:endX="0" android:endY="%d">%s</gradient></aapt:attr>'%(y1,y2,''.join('<item android:offset="%g" android:color="%s"/>'%(o,c) for o,c in st))
    def p(d,fill=None,grad=None,extra=''):
        return '    <path android:pathData="%s" %s>%s</path>\n'%(d,extra+(' android:fillColor="%s"'%fill if fill else ''),grad or '')
    sy=112 if dawn else 205
    circ=lambda x,y,q:'M%g,%ga%g,%g 0 1,0 %g,0a%g,%g 0 1,0 %g,0z'%(x-q,y,q,q,2*q,q,q,-2*q)
    o=p('M0,0h400v420h-400z',grad=lin(D if dawn else N,0,420))
    if not dawn:o+=p(star,'#B3FFF6DC')
    o+=p(circ(292,sy,98),grad='<aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="292" android:centerY="%d" android:gradientRadius="98"><item android:offset="0" android:color="#F2FFF0B8"/><item android:offset="0.3" android:color="#80FFD272"/><item android:offset="1" android:color="#00FFB65C"/></gradient></aapt:attr>'%sy)
    o+=p(circ(292,sy,27),'#FFF0BF')+p(clouds,'#47FFF3D0')
    f=lambda a,b,y1,y2:lin([(0,a),(1,b)],y1,y2)
    o+=p(area(far),grad=f('#8a8c82','#b5aa93',110,220) if dawn else f('#3f8d90','#8fc4b0',110,220))+p(lit,'#6BFFE7B4')+p(area(mid),grad=f('#1f646b','#3b8a88',200,262))+p(tower+small,'#10434B')+p(win,'#FFD272')
    o+=p(area(near),grad=f('#10434b','#1b5a60',236,300))+p(area(front),grad=f('#0a272d',BG,285,345))
    for part in [x for x in pines.split('Z') if x]:o+=p(part+'Z','#0A272D')
    return '<?xml version="1.0" encoding="utf-8"?>\n<vector %s\n    android:width="400dp"\n    android:height="420dp"\n    android:viewportWidth="400"\n    android:viewportHeight="420">\n%s</vector>\n'%(X,o)
if __name__=='__main__':
    open('scene.svg.html','w').write(svg());print(len(svg()),len(vec(True)))
    open('scene_day.xml','w').write(vec(False));open('scene_dawn.xml','w').write(vec(True))
