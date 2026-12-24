#!/usr/bin/env python3
"""Use the native province build menu for manual rail construction in both views."""
from pathlib import Path
from tempfile import TemporaryDirectory
import build_v399s37 as prev
from build_v399s37 import P, PKG, SB, UI, once

SRC=prev.SRC.parent/'v399s38-gameplay'
ROW=P+'RailConstruction399s38;'

def sources(tmp):
    # Retain previous releases as reproducible sources. Remove the retired map
    # launcher and hub shortcut before compilation, including their callbacks.
    yield prev.prev.old.SOURCE
    for src in sorted(prev.prev.SRC.glob('*.java'))+sorted(prev.SRC.glob('*.java')):
        if src.stem=='SupplyMap399s36':
            t=src.read_text()
            # Do not require the player to open a menu before seeing a loaded job.
            a=t.index('            if(builder>0 && session==CFG.game')
            b=t.index('        }finally{sb.setColor(saved);}',a)
            t=t[:a]+'''            int owner=current();
            if(owner>0){
                int[] job=IndustryRules.country(owner).railJob36;
                if(RailConstruction399s38.drawing())route(sb,draft,zoom,true);
                else if(job!=null && valid(owner,job))route(sb,job,zoom,false);
            }
'''+t[b:]
            t=t[:t.index('    static void toolbar(')]+'''    static void toolbar(SpriteBatch sb){RailConstruction399s38.controls(sb);}
    static void note(String text){PBEditSafety.toast(text);}
    static void confirm(int[] j,boolean cancel){RailDesk399s37.confirmJob(j,cancel);}
    static boolean tap(int mx,int my){return RailConstruction399s38.point(mx,my);}
}
'''
        elif src.stem=='RailDesk399s37':
            t=src.read_text()
            i=t.index('    static void menu(')
            j=t.index('    static String estimate(',i)
            t=t[:i]+'''    static void menu(String title,List<String> ranges,OrderMenu$Pick range,Runnable back,int start){
        OrderMenu.show(title,ranges,range,back);
    }

'''+t[j:]
            t=once(t,'if(!HubSupply.mode() || MapPinch385','if(!editing || MapPinch385')
            t=t[:t.index('        int dx=Tilt381.')]+t[t.index('        if(!tap(mx,my))'):]
            assert t.count('HubSupply.mode()')==2
            t=t.replace('HubSupply.mode()','RailConstruction399s38.mapMode()')
        else:
            yield src
            continue
        path=tmp/src.name
        path.write_text(t)
        yield path
    yield from sorted(SRC.glob('*.java'))

def overlay(smali):
    prev.overlay(smali)
    root=smali/PKG
    def swap(n,a,b):
        path=root/(n+'.smali')
        path.write_text(once(path.read_text(),a,b))
    anchor=f'    invoke-static {{v7}}, {P}GameUiPolish399s9;->reorderBuildMenuElements(Ljava/util/List;)V'
    swap('Menu_InGame_Build',anchor,anchor+f'\n    invoke-static {{v7, v5}}, {ROW}->append(Ljava/util/List;I)V')
    # Do not activate the supply view just to preview a normal-map route.
    anchor=f'    invoke-static {{p0}}, {UI}->hubs({SB})V'
    swap('HubSupply',anchor,anchor+f'\n    invoke-static {{p0}}, {ROW}->ordinaryPreview({SB})V')
    swap('Rail361',P+'HubSupply;->mode()Z',ROW+'->showNetwork()Z')
    swap('SupplyMap399s36','    div-int/lit8 v0, v0, 0x7','    div-int/lit8 v0, v0, 0x5')

if __name__=='__main__':
    with TemporaryDirectory(prefix='rail38-') as d:
        prev.prev.old.s34.build('v399s38',list(sources(Path(d))),overlay,__doc__,prev.api)
