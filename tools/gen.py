import json
from PIL import Image
R='src/main/resources/'
def k(*p): return {str(float(t)):v for t,v in p}
def anim(length,bones,loop=True):
    a={"animation_length":length,"bones":bones}
    if loop is not False: a["loop"]=loop
    return a
def st(rot=None,pos=None):
    d={}
    if rot: d["rotation"]=k((0,rot))
    if pos: d["position"]=k((0,pos))
    return d
def osc(length,a,b): return {"rotation":k((0,a),(length/2,b),(length,a))}
LIE_ROOT=st([-90,0,0],[0,2,-12])
lie={"root":LIE_ROOT,
 "body_upper":osc(3,[0,0,0],[5,0,0]),"head":osc(3,[22,-18,0],[28,12,0]),
 "right_arm":st([0,0,28]),"left_arm":osc(3,[-25,0,-18],[-38,0,-14]),"left_hand":st([-70,0,0]),
 "right_leg":st([-38,0,4]),"right_foot":st([72,0,0]),"left_leg":st([0,0,-6])}
A={}
for n in ["downed","specialpose.idle","specialpose.walk","specialpose.run","specialpose.sneaking","specialpose.sneak_walk",
          "specialpose.swim","specialpose.swimming","specialpose.sit","specialpose.sleep",
          "idle","walk","sprint","sneaking","sneaking.walk","swimming","sit"]:
    A[n]=anim(3,lie)
# forcejeo: abajo
A["duel_bottom"]=anim(.6,{"root":{"rotation":k((0,[-90,-4,0]),(.3,[-90,4,0]),(.6,[-90,-4,0])),"position":k((0,[0,2,-12]))},
 "head":osc(.6,[20,-25,0],[20,25,0]),"body_upper":osc(.6,[8,0,-4],[14,0,4]),
 "right_arm":osc(.6,[-95,0,-8],[-70,0,8]),"right_hand":osc(.6,[-20,0,0],[-55,0,0]),
 "left_arm":osc(.6,[-70,0,-8],[-95,0,8]),"left_hand":osc(.6,[-55,0,0],[-20,0,0]),
 "right_leg":osc(.6,[-45,0,8],[-10,0,8]),"right_foot":osc(.6,[85,0,0],[20,0,0]),
 "left_leg":osc(.6,[-10,0,-8],[-45,0,-8]),"left_foot":osc(.6,[20,0,0],[85,0,0])})
# forcejeo: arriba, a horcajadas
KNEEL={"right_leg":st([-55,0,30]),"right_foot":st([140,0,0]),"left_leg":st([-55,0,-30]),"left_foot":st([140,0,0])}
A["duel_top"]=anim(.6,dict(KNEEL,root={"position":k((0,[0,-3,3]),(.3,[0,-2,2]),(.6,[0,-3,3]))},
 body_upper=osc(.6,[30,6,0],[40,-6,0]),head=osc(.6,[5,0,0],[15,0,0]),
 right_arm=osc(.6,[-80,0,-6],[-55,0,-6]),right_hand=osc(.6,[-10,0,0],[-45,0,0]),
 left_arm=osc(.6,[-55,0,6],[-80,0,6]),left_hand=osc(.6,[-45,0,0],[-10,0,0])))
# liberado
A["freed_winner"]=anim(1.6,{
 "root":{"rotation":k((0,[-90,0,0]),(.3,[-95,0,0]),(.6,[-45,0,0]),(.9,[0,0,0]),(1.6,[0,0,0])),
         "position":k((0,[0,2,-12]),(.3,[0,2,-12]),(.6,[0,1,-6]),(.9,[0,0,0]),(1.6,[0,0,0]))},
 "right_arm":{"rotation":k((0,[-85,0,0]),(.3,[-100,0,0]),(.6,[20,0,20]),(1.1,[-165,0,15]),(1.3,[-130,0,15]),(1.6,[-165,0,15]))},
 "left_arm":{"rotation":k((0,[-85,0,0]),(.3,[-100,0,0]),(.6,[20,0,-20]),(1.6,[0,0,-8]))},
 "right_leg":{"rotation":k((0,[-40,0,0]),(.3,[-90,0,0]),(.6,[-50,0,0]),(.9,[0,0,6]),(1.6,[0,0,6]))},
 "right_foot":{"rotation":k((0,[70,0,0]),(.3,[30,0,0]),(.6,[60,0,0]),(.9,[0,0,0]))},
 "left_leg":{"rotation":k((0,[0,0,0]),(.6,[-30,0,0]),(.9,[0,0,-6]),(1.6,[0,0,-6]))},
 "head":{"rotation":k((0,[20,0,0]),(.9,[0,0,0]),(1.2,[-15,0,0]),(1.6,[0,0,0]))}},"hold_on_last_frame")
A["freed_loser"]=anim(1.6,{
 "root":{"rotation":k((0,[0,0,0]),(.35,[-30,0,0]),(.75,[-20,0,0]),(1.2,[0,0,0])),
         "position":k((0,[0,-3,3]),(.35,[0,5,14]),(.75,[0,-9,20]),(1.2,[0,-9,20]),(1.6,[0,0,18]))},
 "body_upper":{"rotation":k((0,[30,0,0]),(.35,[-20,0,0]),(.75,[10,0,0]),(1.6,[15,0,0]))},
 "head":{"rotation":k((0,[0,0,0]),(.35,[-25,0,0]),(.9,[20,-20,0]),(1.2,[20,20,0]),(1.6,[10,0,0]))},
 "right_arm":{"rotation":k((0,[-70,0,0]),(.35,[-140,0,45]),(.75,[35,0,20]),(1.6,[0,0,6]))},
 "left_arm":{"rotation":k((0,[-70,0,0]),(.35,[-140,0,-45]),(.75,[35,0,-20]),(1.6,[0,0,-6]))},
 "right_leg":{"rotation":k((0,[-55,0,30]),(.35,[-60,0,10]),(.75,[-85,0,12]),(1.2,[-85,0,12]),(1.6,[0,0,3]))},
 "right_foot":{"rotation":k((0,[140,0,0]),(.35,[30,0,0]),(.75,[10,0,0]),(1.6,[0,0,0]))},
 "left_leg":{"rotation":k((0,[-55,0,-30]),(.35,[-30,0,-10]),(.75,[-85,0,-12]),(1.2,[-85,0,-12]),(1.6,[0,0,-3]))},
 "left_foot":{"rotation":k((0,[140,0,0]),(.35,[60,0,0]),(.75,[10,0,0]),(1.6,[0,0,0]))}},"hold_on_last_frame")
# remate
def kf(*p): return {"rotation":k(*p)}
A["finish_attacker"]=anim(2,dict(KNEEL,root={"position":k((0,[0,-3,3]),(.8,[0,-1,4]),(1.05,[0,-4,1]),(2,[0,-3,3]))},
 body_upper=kf((0,[30,0,0]),(.8,[-18,0,0]),(1.05,[55,0,0]),(1.4,[55,0,0]),(2,[10,0,0])),
 head=kf((0,[10,0,0]),(.8,[-10,0,0]),(1.05,[10,0,0]),(2,[25,0,0])),
 right_arm=kf((0,[-65,0,0]),(.8,[-185,0,-12]),(1.05,[-70,0,-12]),(1.4,[-70,0,-12]),(2,[-10,0,8])),
 left_arm=kf((0,[-65,0,0]),(.8,[-185,0,12]),(1.05,[-70,0,12]),(1.4,[-70,0,12]),(2,[-10,0,-8])),
 right_hand=kf((0,[-20,0,0]),(.8,[-40,0,0]),(1.05,[0,0,0])),left_hand=kf((0,[-20,0,0]),(.8,[-40,0,0]),(1.05,[0,0,0]))),"hold_on_last_frame")
A["finish_victim"]=anim(2,{"root":{"rotation":k((0,[-90,0,0])),"position":k((0,[0,2,-12]),(1.05,[0,2,-12]),(1.15,[0,4,-12]),(1.3,[0,2,-12]))},
 "body_upper":kf((0,[8,0,0]),(1.05,[-4,0,0]),(1.15,[20,0,0]),(1.5,[0,0,0])),
 "head":kf((0,[25,0,0]),(.8,[30,10,0]),(1.15,[35,0,0]),(1.6,[-8,40,0])),
 "right_arm":kf((0,[-90,0,0]),(.8,[-120,0,-15]),(1.15,[-60,0,30]),(1.6,[0,0,65])),
 "left_arm":kf((0,[-90,0,0]),(.8,[-120,0,15]),(1.15,[-60,0,-30]),(1.6,[0,0,-65])),
 "right_leg":kf((0,[-30,0,0]),(1.15,[-55,0,8]),(1.6,[0,0,8])),"right_foot":kf((0,[50,0,0]),(1.15,[60,0,0]),(1.6,[0,0,0])),
 "left_leg":kf((0,[0,0,0]),(1.15,[-35,0,-8]),(1.6,[0,0,-8]))},"hold_on_last_frame")
json.dump({"format_version":"1.8.0","animations":A},open(R+'morpher_defaults/downed.animation.json','w'),indent=1)

# calavera 32x32 trazada sobre las proporciones de la referencia
from PIL import ImageDraw
im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
EDGE=(176,190,188,255);MINT=(168,204,196,255);LIGHT=(190,218,212,255);K=(4,10,12,255)
def box(x0,y0,x1,y1,c): d.rectangle([x0,y0,x1-1,y1-1],fill=c)
# contorno: craneo, pomulos y mandibula
box(9,0,23,2,EDGE); box(5,1,27,3,EDGE); box(4,3,28,13,EDGE); box(3,13,29,23,EDGE); box(5,23,27,25,EDGE); box(10,24,22,31,EDGE)
# relleno menta
box(10,1,22,3,MINT); box(6,3,26,13,MINT); box(5,13,27,23,MINT); box(7,23,25,24,MINT); box(11,24,21,30,MINT)
box(11,3,21,6,LIGHT); box(11,28,21,30,LIGHT)
# cuencas en forma de cruz redondeada
for x in (6,18):
    box(x+2,13,x+6,21,K); box(x,15,x+8,19,K)
# nariz
box(15,23,17,25,K)
im.save(R+'assets/skysquidutils/textures/gui/skull.png')
im.resize((64,64),Image.NEAREST).save(R+'icon.png')
