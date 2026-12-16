import os,re,scene
G='/home/claude/gh/app/src/main/';R=G+'res/'
H='<?xml version="1.0" encoding="utf-8"?>\n';X='xmlns:android="http://schemas.android.com/apk/res/android"'
w=lambda p,s:open(R+p,'w').write(H+s)
def el(t,kids='',**a):
    at=''.join('\n    android:%s="%s"'%(k,v) for k,v in a.items())
    return '<%s%s%s'%(t,at,'>\n'+kids+'</%s>\n'%t if kids else ' />\n')
A=lambda i:'@+id/'+i
MP,WC='match_parent','wrap_content'
def root(t,kids,**a):return el(t,kids,**a).replace('<'+t,'<%s %s'%(t,X),1)
tx=lambda i,c,size,**a:el('TextView',**{**({'id':A(i)} if i else {}),'layout_width':WC,'layout_height':WC,'maxLines':'1','textColor':'@color/'+c,'textSize':'%gdp'%size,**a})
head=el('LinearLayout',
  el('LinearLayout',tx(None,'ink',30,text='Heute',textStyle='bold',fontFamily='sans-serif-black',includeFontPadding='false')+tx('date','ink',14,textStyle='bold',layout_marginTop='2dp'),layout_width='0dp',layout_height=WC,layout_weight='1',orientation='vertical')
  +el('ImageView',id=A('plus'),layout_width='48dp',layout_height='48dp',background='@drawable/circle_gold',contentDescription='Neue Aufgabe',padding='11dp',src='@drawable/ic_plus'),
  id=A('head'),layout_width=MP,layout_height='72dp',gravity='center_vertical',orientation='horizontal',paddingStart='20dp',paddingEnd='14dp')
below=el('LinearLayout',tx('soonTitle','ink',15,text='Demnächst',textStyle='bold',layout_width=MP,layout_height='30dp',gravity='center_vertical')+el('LinearLayout',id=A('soon'),layout_width=MP,layout_height=WC,orientation='vertical'),
  id=A('below'),layout_width=MP,layout_height=WC,orientation='vertical',paddingStart='20dp',paddingEnd='20dp',paddingBottom='10dp')
w('layout/widget.xml',root('FrameLayout',
  el('ImageView',id=A('scene'),layout_width=MP,layout_height=MP,scaleType='centerCrop',src='@drawable/scene_day',importantForAccessibility='no')
  +el('ImageView',layout_width=MP,layout_height=MP,src='@drawable/widget_shade',scaleType='fitXY',importantForAccessibility='no')
  +el('LinearLayout',head+el('LinearLayout',id=A('today'),layout_width=MP,layout_height='0dp',layout_weight='1',gravity='bottom',orientation='vertical',layout_marginBottom='6dp')+below,layout_width=MP,layout_height=MP,orientation='vertical'),
  id='@android:id/background',layout_width=MP,layout_height=MP,background='@drawable/widget_bg',clipToOutline='true'))
def row(name,bg,ring,col,style,more):
    w('layout/%s.xml'%name,root('FrameLayout',el('LinearLayout',
      el('ImageView',id=A('ring'),layout_width='50dp',layout_height='50dp',padding='12dp',src='@drawable/'+ring)
      +el('LinearLayout',tx('name',col,16,layout_width=MP,ellipsize='end',textStyle=style)+more,id=A('text'),layout_width='0dp',layout_height=MP,layout_weight='1',gravity='center_vertical',orientation='vertical',paddingEnd='14dp'),
      layout_width=MP,layout_height=MP,background='@drawable/'+bg,gravity='center_vertical',orientation='horizontal'),layout_width=MP,layout_height='56dp',paddingStart='12dp',paddingEnd='12dp',paddingTop='3dp',paddingBottom='3dp'))
row('row_open','card','ring','ink','bold',tx('info','soft',13,layout_width=MP,ellipsize='end',visibility='gone')+tx('late','late',13,layout_width=MP,ellipsize='end',textStyle='bold',visibility='gone'))
row('row_done','card_done','ring_done','soft','normal','')
w('layout/row_note.xml',root('FrameLayout',tx('name','ink',15,layout_width=MP,layout_height=MP,background='@drawable/card_done',gravity='center',textStyle='bold'),layout_width=MP,layout_height='56dp',paddingStart='12dp',paddingEnd='12dp',paddingTop='3dp',paddingBottom='3dp'))
w('layout/row_soon.xml',root('LinearLayout',tx('name','ink',15,layout_width='0dp',layout_weight='1',ellipsize='end')+tx('info','gold',14,layout_marginStart='12dp',textStyle='bold'),id=A('row'),layout_width=MP,layout_height='30dp',gravity='center_vertical',orientation='horizontal'))
sh=lambda fill,rad,st='':'<shape %s android:shape="rectangle">\n    %s\n    <corners android:radius="%s" />\n%s</shape>\n'%(X,fill,rad,st)
w('drawable/card.xml',sh('<gradient android:angle="270" android:startColor="#F01B3D46" android:endColor="#F0132D34" />','18dp','    <stroke android:width="1dp" android:color="#24FFFFFF" />\n'))
w('drawable/card_done.xml',sh('<solid android:color="#D90F252B" />','18dp'))
w('drawable/widget_shade.xml',sh('<gradient android:angle="270" android:startColor="#B30A2A33" android:centerColor="#000A2A33" android:centerY="0.26" android:endColor="#8008191D" />','0dp'))
w('drawable/circle_gold.xml','<shape %s android:shape="oval">\n    <gradient android:angle="315" android:startColor="#FFE6A6" android:centerColor="#FFC857" android:endColor="#F2A93B" />\n</shape>\n'%X)
open(R+'drawable/scene_day.xml','w').write(scene.vec(False));open(R+'drawable/scene_dawn.xml','w').write(scene.vec(True))
v=lambda n,body:w('drawable/%s.xml'%n,'<vector %s\n    android:width="108dp"\n    android:height="108dp"\n    android:viewportWidth="108"\n    android:viewportHeight="108">\n%s</vector>\n'%(X,body))
P=lambda d,c:'    <path android:pathData="%s" android:fillColor="%s" />\n'%(d,c)
v('ic_launcher_front',P('M54,26a17,17 0 1,0 0.01,0z','#FFD272')+P('M0,78L28,52L40,62L58,42L80,64L90,56L108,74V108H0Z','#3F9A98')+P('M58,42L80,64L66,60L60,50Z','#CFE3C0')+P('M0,86L24,70L46,80L72,68L108,84V108H0Z','#0E3A42')
  +'    <path android:pathData="M42,70L51,79L68,58" android:strokeColor="#FDF4DD" android:strokeWidth="7" android:strokeLineCap="round" android:strokeLineJoin="round" />\n')
w('values/colors.xml','<resources>\n'+''.join('    <color name="%s">%s</color>\n'%q for q in [('ground','#08191D'),('sky','#0A2A33'),('ink','#FDF4DD'),('soft','#A5BCBA'),('late','#FF9D87'),('gold','#FFC857'),('on_gold','#1D1A0C'),('icon_ground','#14505A')])+'</resources>\n')
p=R+'values/styles.xml';s=open(p).read()
s=s.replace('Theme.DeviceDefault.DayNight','Theme.DeviceDefault').replace('@color/band','@color/sky').replace('@bool/light','false').replace('    <bool name="light">true</bool>\n','');open(p,'w').write(s)
for f in ['values-night/colors.xml','values-night/bools.xml','drawable/pill.xml']:
    if os.path.exists(R+f):os.remove(R+f)
if os.path.isdir(R+'values-night'):os.rmdir(R+'values-night')
for f in ['ring','ring_done']:
    p=R+'drawable/%s.xml'%f;s=open(p).read().replace('android:strokeWidth="2"','android:strokeWidth="2.6"');open(p,'w').write(s)
# Java
p=G+'java/ch/merkliste/app/Widget.java';s=open(p).read()
def r(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a);s=s.replace(a,b)
a=s.index('        // Höhen in dp');b=s.index('        RemoteViews v = new')
s=s[:a]+'''        // Höhen in dp: Kopf 72, Zeile 56, "Demnächst" 40 + 30 pro Zeile
        int rest = height - 72 - 6;
        int below = height < 200 ? 0 : Math.min(soon.size(), height < 320 ? 1 : height < 430 ? 2 : 4);
        while (below > 0 && rest - 40 - 30 * below < 56 * Math.max(1, Math.min(open.size(), 3))) below--;
        if (below > 0) rest -= 40 + 30 * below;
        int lines = Math.max(1, rest / 56);

'''+s[b:]
r('        v.setOnClickPendingIntent(R.id.add, open(c, "new", ""));\n        v.setViewVisibility(R.id.plus, button ? View.GONE : View.VISIBLE);\n        v.setViewVisibility(R.id.date, button ? View.VISIBLE : View.GONE);\n        v.setViewVisibility(R.id.add, button ? View.VISIBLE : View.GONE);\n        v.setViewVisibility(R.id.below, below > 0 || button ? View.VISIBLE : View.GONE);\n        v.setViewVisibility(R.id.soonTitle, below > 0 ? View.VISIBLE : View.GONE);\n',
  '        v.setViewVisibility(R.id.below, below > 0 ? View.VISIBLE : View.GONE);\n        // Ist alles erledigt, geht die Sonne auf.\n        v.setImageViewResource(R.id.scene, open.isEmpty() ? R.drawable.scene_dawn : R.drawable.scene_day);\n')
r('"EE d. MMM"','"EEEE, d. MMMM"')
r('"Heute ist nichts geplant"','"Heute hast du frei"')
open(p,'w').write(s)
p=G+'java/ch/merkliste/app/Reminders.java';s=open(p).read();r('R.color.band','R.color.sky');open(p,'w').write(s)
