import json, re
from playwright.sync_api import sync_playwright
calls=[]; log=[]; st={'n503':0,'design':0,'critic':0,'prompts':{}}
def models(route, request):
    route.fulfill(status=200,content_type='application/json',body=json.dumps({"models":[{"name":"models/gemini-3.1-flash-lite","supportedGenerationMethods":["generateContent"]}]}))
def design(fantasy, n):
    d={"reality":"fantastic" if fantasy else "mundane","title":"Ash Road","premise":"Cross the ash road to save a brother.","world_intro":"A burnt country.\nTolls everywhere.",
     "character":{"name":"Mara" if n==1 else "Tovek","concept":"A farmhand","age":24,"lifespan_years":70,"traits":{"Body":"Capable","Mind":"Capable","Will":"Capable","Charm":"Weak","Fortune":"Capable"},
       "skills":{"Foraging":"Capable"},"abilities":{"Quiet step":"x"} if fantasy else {},"condition":["Bruised ribs"],"resources":{"Food":"full","Water":"steady"},"items":["Rusty lantern","Bread"]},
     "needs":{"Food":2,"Water":1},"goals":["Reach the coast"],"arc":{"title":"The Road","goal":"Find the brother","stage":"setup"},"plan":"x",
     "bible":{"laws":["Ash falls every night"],"regions":[{"name":r+str(i),"what":"x"} for i in range(5 if n>1 else 1) for r in ["Reg"]],"factions":[{"name":"Toll Guild","aims":"control roads"}] + ([{"name":"F%d"%i,"aims":"a"} for i in range(5)] if n>1 else []),
       "figures":[{"name":"Warden Ilse","role":"guild head","where":"Fort Cinder"}]+([{"name":"P%d"%i,"role":"r","where":"w"} for i in range(6)] if n>1 else []),"places":[{"name":"Fort Cinder","what":"guild seat"},{"name":"Salt Barn","what":"start"}]+([{"name":"Pl%d"%i,"what":"w"} for i in range(6)] if n>1 else []),"calendar":"Seasons of ash"},
     "seeds":[{"title":"Toll gate","stakes":"coin"}]*(3 if n==1 else 9),
     "beats":[{"stage":"setup","text":"Leave the barn","if_player_diverges":"bend"}],"known_at_start":["Salt Barn"]}
    if fantasy: d["progression"]={"name":"Ember path","levels":["Spark 1","Spark 2","Spark 3","Spark 4","Spark 5","Spark 6","Flame","Flame 2","Blaze"],"gate_levels":["flame","blaze"],"fed_by":["Foraging","cultivation"]}
    return d
def gem(route, request):
    body=json.loads(request.post_data)
    sysm=body['systemInstruction']['parts'][0]['text']; user=body['contents'][0]['parts'][0]['text']
    log.append('model:'+request.url.split('/models/')[1].split(':')[0]); calls.append(user[:24])
    if user.startswith('DESIGN STEP 1') and st['n503']==0:
        st['n503']=1; route.fulfill(status=503,content_type='application/json',body='{"error":{"message":"busy"}}'); return
    if user.startswith('DESIGN STEP') or user.startswith('TOP-UP'):
        if user.startswith('DESIGN STEP 1'): st['design']+=1
        st['prompts']['step'+user[12:13]+'_%d'%st['design']]=user
        fantasy=True
        full=design(fantasy, 2)
        if user.startswith('DESIGN STEP 1'):
            out={k:full[k] for k in ['reality','title','premise','character','needs','goals','arc','plan','progression']}; out['laws']=full['bible']['laws']; out['calendar']='x'; out['culture']='chinese'
            out['character']['skill_core']={'Foraging':'Body'}; out['brief_reading']='You want a road story.'; out['ladder_why']='Open ember path.'
            out['character']['name']='Tovek'
            if 'CHANGE' in user: out['title']='Changed Road'
        elif user.startswith('DESIGN STEP 2'):
            b=full['bible']; out={'bible':{k:b[k] for k in ['regions','factions','figures','places']},'known_at_start':['Salt Barn']}
            if st['design']==1 and not st.get('topup_done'): out['bible']['regions']=out['bible']['regions'][:1]; out['bible']['places']=out['bible']['places'][:3]
        elif user.startswith('DESIGN STEP 3'):
            out={'world_intro':full['world_intro'],'seeds':[{'title':'T%d'%i,'stakes':'s','when':'early','min_level':0} for i in range(9)],'beats':full['beats']}
        else:
            st['topup_done']=1
            out={'bible':{'regions':[{'name':'Extra%d'%i,'what':'x'} for i in range(5)],'factions':[],'figures':[],'places':[{'name':'PlX%d'%i,'what':'x'} for i in range(6)]},'progression_levels_to_add':[],'known_add':[]}
    elif sysm.startswith('You are the world-builder'):
        st['grow']=st.get('grow',0)+1
        out={"note":"A rival sect opens a toll post.","bible_add":{"factions":[{"name":"Grey Toll","aims":"tax the road","strength":"Low"}],"places":[{"name":"Toll Post","what":"new"}],"figures":[{"name":"Reeve Dax","role":"toll","where":"Toll Post"}]},"seeds":[{"title":"Toll dispute","stakes":"coin"}],"threads":["Who funds the toll?"]}
    elif sysm.startswith('You check a game world'):
        st['critic']+=1
        out={"checks":[{"id":"opposed","ok":False,"note":"Factions do not oppose each other."},{"id":"stakes","ok":True,"note":""}]}
    elif user.startswith('BEGIN THE STORY'):
        out={"narration":"Tovek wakes in a cold barn.\n\n\"Up,\" says Tam.\n\nYou rise.","thoughts":"Not again.","beat":"Woke in a barn","when":"Day 1, dawn","options":[{"text":"I ask Tam where we are","kind":"say","trait":"Charm"}],
             "npcs":[{"name":"Old Tam","goal":"coast","attitude":"wary","bond":"stranger","age":60}],"bible_reveal":["Fort Cinder"]}
    elif 'reviewing a finished session' in sysm:
        st['prompts']['report']=user
        out={"overall":"A short life.","titles":["Ash Walker"],"lessons":[],"review_notes":["Do not repeat names."],"echoes":[]}
    elif 'ROUTINE:' in user:
        st['prompts']['routine']=user
        out={"narration":"Weeks pass in a blur of drills.\n\nBy winter your hands are hard.","beat":"Weeks of drills","time_passed":"30 days","advances_ladder":True,"grade":"good","training":[{"skill":"Foraging","quality":"mentor","n":6}]}
    elif sysm.startswith('You are the rules referee'):
        st['interp']=st.get('interp',0)+1
        out={'parts':[{'i':0,'check':({'trait':'Body','skill':'','difficulty':'Hard','why':'wall'} if 'climb' in user else None)},{'i':1,'check':None}]}
    elif sysm.startswith('You help a player'):
        out={"actions":["Ask Tam about the toll, quietly","Check the barn door","Eat some bread"]}
    else:
        a=user.split('PLAYER ACTION (whole message):\n')[1].split('\n')[0]
        st['prompts']['turn']=user; st.setdefault('turns',[]).append(a)
        if 'PARTS TO PLAY' in user:
            plist=re.findall(r'^\d+\. (.+)$',user.split('PARTS TO PLAY')[1].split('LENGTH:')[0],re.M)
        else: plist=['He walks','He eats']
        if a.startswith('dig') and 'LEFT SOME PARTS' not in user and not st.get('dig'):
            st['dig']=1; plist=plist[:1]
        co={int(x):y for x,y in re.findall(r'part (\d) = (\w+)',user)}
        parts=[]
        for i,pt in enumerate(plist):
            chk=None
            if i==0 and a.startswith('climb'): chk={"skill":"Foraging","difficulty":"Hard","why":"wall","purpose":"improve","claimed_outcome":co.get(1,'disaster'),"result":"You reach the top."}
            if i==1 and a.startswith('climb'): chk={"skill":"Mind","difficulty":"Fair","why":"find route","purpose":"maintain","claimed_outcome":co.get(2,'disaster'),"result":"You spot a ledge."}
            if a.startswith('advance') and i==0: chk={"skill":"Will","difficulty":"Hard","why":"breakthrough to the next realm","claimed_outcome":"success","result":"It works."}
            parts.append({"action":pt,"narration":"Part %d: %s.\n\n\"Go on,\" says Tam."%(i+1,pt),"time":{"minutes":30},"check":chk})
        out={"parts":parts,"thoughts":"Fine.","beat":"Did things","mc_took_it":"He took it calmly.","twist":False}
        if a.startswith('bury'): out['items_add']=["Rusty lantern (buried)"]
        if a.startswith('climb') and len(plist)<9: out['next_up']=[]
        if a.startswith('end'): out={"parts":[{"action":"End","narration":"The world ends.","time":{"minutes":1},"check":None}],"ended":{"how":"death","note":"Taken."}}
        if 'Vance' in a: pass
    route.fulfill(status=200,content_type='application/json',body=json.dumps({"candidates":[{"content":{"parts":[{"text":json.dumps(out)}]}}]}))

def begin(pg, genre):
    pg.click('nav button:has-text("Worlds")'); pg.click('button:has-text("New world")')
    pg.click(f'.chip:has-text("{genre}")'); pg.click('button:has-text("Begin")')
    pg.wait_for_selector('button:has-text("Begin story")',timeout=15000)
def settle(pg): pg.wait_for_function("!document.querySelector('.thinking')",timeout=20000)

with sync_playwright() as p:
    b=p.chromium.launch(); ctx=b.new_context(viewport={'width':390,'height':844},device_scale_factor=1)
    pg=ctx.new_page(); errs=[]
    pg.on('pageerror',lambda e:errs.append(str(e)))
    pg.on('console',lambda m: errs.append(m.text) if m.type=='error' and 'fonts' not in m.text and 'ERR_' not in m.text and '503' not in m.text else None)
    pg.route(re.compile(r'.*generativelanguage.*:generateContent'),gem)
    pg.route(re.compile(r'.*generativelanguage.*/models\?pageSize.*'),models)
    pg.route('**/fonts.g*/**',lambda r:r.abort())
    pg.goto('file:///home/claude/worlds/worlds.html?test')
    pg.evaluate("""localStorage.setItem('worlds.settings',JSON.stringify({brain:'gemini',geminiKey:'K',geminiModel:'gemini-3.1-flash-lite',geminiArchitect:'gemini-arch-x',worldCheck:true}));
      localStorage.setItem('worlds.global',JSON.stringify({notes:[{text:'Great job praising'}],titles:[],lessons:[],feedback:[],echoes:[]}))""")
    pg.reload()
    begin(pg,'Fantasy')
    prev=pg.inner_text('#play'); print('PREVIEW:', prev.replace('\n',' | ')[:420])
    print('architect model used:', [m for m in log if 'arch' in m][:3], '| designs:',st['design'],'critics:',st['critic'])
    print('stages:', [k for k in st['prompts'] if k.startswith('step')], '| culture in step2:', 'CULTURE: Chinese' in st['prompts'].get('step2_1','') or 'CULTURE: Chinese' in st['prompts'].get('step1_1',''), '| topup:', st.get('topup_done'))
    pg.screenshot(path='p_preview.png')
    # change something
    pg.click('button:has-text("Change something")'); pg.fill('#chg','CHANGE the name'); pg.click('button:has-text("Redesign with this")')
    pg.wait_for_selector('button:has-text("Begin story")',timeout=15000); print('after change title:', pg.inner_text('#play h2'))
    pg.click('button:has-text("Begin story")'); pg.wait_for_selector('.story p.say',timeout=15000)
    print('say blocks:', pg.locator('.story p.say').count())
    print('strip visible:', pg.locator('.strip').is_visible(), pg.inner_text('.strip') if pg.locator('.strip').is_visible() else '')
    pg.click('button:has-text("Status")'); pg.wait_for_selector('.sheet')
    now=pg.inner_text('.sheet'); print('NOW TAB:', now.replace('\n',' | ')[:500])
    for t in ['Nearby','World','More']:
        pg.click(f'.sheet .chip:has-text("{t}")'); print(t,'->',pg.inner_text('.sheet').replace('\n',' | ')[40:260])
    pg.click('.sheet .chip:has-text("World")'); w=pg.inner_text('.sheet'); print('World shows hidden Ember Court?', 'Ember Court' in w, '| Fort Cinder known:', 'Fort Cinder' in w)
    pg.screenshot(path='p_world.png')
    pg.click('.sheet .chip:has-text("Me")'); pg.screenshot(path='p_now.png')
    pg.click('.sheet button:has-text("Close")')
    pg.fill('#action','climb the wall, look for a route, rest; eat some bread'); pg.click('button:has-text("Send")'); pg.wait_for_selector('.dice .res',timeout=15000); settle(pg)
    last=pg.locator('.turn').last
    print('PART LABELS:', last.locator('.you').all_inner_texts())
    print('PART BLOCKS (story divs):', last.locator('.story').count(), '| dice:', last.locator('.dice').count(), '| order:', last.evaluate("el=>[...el.children].map(c=>c.className.split(' ')[0]).join(',')"))
    print('RESULTS:', pg.locator('.dice .res').all_inner_texts(), '| first dice:', last.locator('.dice').first.inner_text()[:90])
    pg.click('.dice >> nth=-1'); print('BREAKDOWN:', pg.locator('.dice .more:visible').all_inner_texts())
    print('TOOK IT tap:', pg.locator('.you.tap').count())
    pg.screenshot(path='p_turn.png')
    pg.fill('#action','dig a pit'); pg.click('button:has-text("Send")'); settle(pg); print('retry for missing parts:', 'LEFT SOME PARTS' in st['prompts']['turn'])
    pg.fill('#action','bury the lantern'); pg.click('button:has-text("Send")'); settle(pg)
    items=pg.evaluate("(()=>{const i=JSON.parse(localStorage.getItem('worlds.index'));return JSON.parse(localStorage.getItem('worlds.world.'+i[i.length-1].id)).items})()"); print('ITEMS after bury:', items)
    # 10 comma actions: cap 8, rest carried
    pg.fill('#action','a1 go, a2 go, a3 go, a4 go, a5 go, a6 go, a7 go, a8 go, a9 go, a10 go'); pg.click('button:has-text("Send")'); settle(pg)
    print('10 actions -> blocks:', pg.locator('.turn').last.locator('.story').count(), '| still ahead:', pg.locator('.nextup').all_inner_texts())
    # quoted comma stays one action
    pg.fill('#action','I say, "Hello, friend", walk on'); pg.click('button:has-text("Send")'); settle(pg); print('quote split:', pg.locator('.turn').last.locator('.you').all_inner_texts())
    # days: 1 day = turn, 7 days = routine
    pg.click('button[aria-label^="Skip days"]'); pg.click('.daybar .chip:has-text("7 days")'); print('days label:', pg.locator('button[aria-label^="Skip days"]').inner_text())
    pg.fill('#action','train at dawn'); pg.click('button:has-text("Send")'); settle(pg)
    print('routine prompt periods:', 'PERIODS' in st['prompts']['routine'], '| montage shown:', 'Weeks pass' in pg.inner_text('#play'), '| label reset:', pg.locator('button[aria-label^="Skip days"]').inner_text())
    pg.click('button[aria-label^="Skip days"]'); pg.fill('.daybar input','30'); pg.fill('#action',''); pg.click('button:has-text("Send")'); settle(pg)
    print('empty-box skip used nature:', 'normally would' in st['prompts']['routine'])
    pg.click('button[aria-label^="Skip days"]'); pg.click('.daybar .chip:has-text("1 day")'); pg.fill('#action','tend the fire'); pg.click('button:has-text("Send")'); settle(pg); print('1 day -> turn with span:', 'TIME SPAN' in st['prompts']['turn'])
    # menu
    pg.click('button[aria-label^="Interactables"]'); pg.wait_for_selector('.tray'); chips=pg.locator('.tray .chip'); print("tray chips:", chips.count()); chips.count() and chips.first.click(); print("btn:", pg.inner_text('button[aria-label^="Interactables"]'))
    pg.click('.tray button:has-text("Close")'); print("tray hidden:", pg.locator('.tray').is_hidden())
    pg.fill('#action',''); pg.click('button[aria-label="Let the character decide"]'); settle(pg); print('decide turn parts:', pg.locator('.turn').last.locator('.story').count())
    pg.fill('#action','advance now'); pg.click('button:has-text("Send")'); settle(pg); print('CHANGES last:', pg.locator('.changes').last.inner_text().replace('\n',' | '))
    pg.click('button:has-text("Status")'); pg.wait_for_selector('.sheet'); me=pg.inner_text('.sheet'); print('ME:', me.replace('\n',' | ')[:700]); pg.screenshot(path='p_now.png'); pg.click('.sheet button:has-text("Close")')
    # --- v5 final checks
    pg.evaluate("__atlas.settings.twostep=true")
    pg.fill('#action','climb the wall, look around'); pg.click('button:has-text("Send")'); settle(pg)
    print('twostep: interp calls', st.get('interp'), '| prompt has resolved:', 'CHECKS ALREADY RESOLVED' in st['prompts']['turn'], '| dice pills:', pg.locator('.turn').last.locator('.dice').count(), '| plates:', pg.locator('.plate').count())
    pg.evaluate("__atlas.settings.twostep=false")
    for k in range(3):
        pg.fill('#action','practice swordwork'); pg.click('button:has-text("Send")'); settle(pg)
    print('habits:', pg.evaluate("__atlas.P.w.habits"), '| chronicle:', pg.evaluate("__atlas.P.w.chronicle.length"), '| seedGate:', pg.evaluate("Object.keys(__atlas.P.w.seedGate).length"))
    pg.click('button[aria-label^="Interactables"]'); pg.wait_for_selector('.tray'); print('tray text has [object:', '[object' in pg.inner_text('.tray')); pg.click('.tray button:has-text("Close")')
    pg.click('button:has-text("Status")'); pg.wait_for_selector('.sheet'); pg.click('.sheet button:has-text("More")'); print('history shown:', 'History of this world' in pg.inner_text('.sheet')); print('[object in sheet:', '[object' in pg.inner_text('.sheet')); pg.click('.sheet button:has-text("Close")')
    pg.screenshot(path='v5_play.png')
    pg.click('button[aria-label^="Interactables"]'); pg.wait_for_timeout(200); pg.screenshot(path='v5_tray.png'); pg.click('.tray button:has-text("Close")')
    pg.click('button:has-text("Status")'); pg.wait_for_selector('.sheet'); pg.wait_for_timeout(200); pg.screenshot(path='v5_status.png'); pg.click('.sheet button:has-text("Close")')
    print('metrics:', pg.evaluate("JSON.stringify({ig:__atlas.worldMetrics(__atlas.P.w).ignoredPartsPct, sync:__atlas.worldMetrics(__atlas.P.w).sync, fixes:__atlas.worldMetrics(__atlas.P.w).fixes})"))
    wm=pg.evaluate("(()=>{const i=JSON.parse(localStorage.getItem('worlds.index'));const w=JSON.parse(localStorage.getItem('worlds.world.'+i[i.length-1].id));return {lastTwist:w.lastTwist,turns:w.turns.length,skillCore:w.skillCore}})()"); print('STATE', wm)
    # settings
    pg.click('button:has-text("Back")'); pg.click('nav button:has-text("Settings")')
    s=pg.inner_text('main'); print('settings: proposed section', 'Suggested rules' in s, '| notes approved list empty:', 'Approved rules' not in s, '| version', re.findall(r'version [\d.]+',s))
    ex=pg.evaluate("JSON.parse(localStorage.getItem('worlds.global')).proposed.map(x=>x.text)"); print('proposed after migration:', ex)
    # export has metrics
    with pg.expect_download() as d: pg.click('button:has-text("Save a backup file")')
    path=d.value.path(); data=json.load(open(path)); m=data['feedback']['worlds'][-1]['metrics']; print('METRICS', m); print('key leaked:', 'geminiKey' in json.dumps(data))
    # import old files
    base='/tmp/claude-0/-home-claude/934378a7-3e0c-5772-bd15-95f9eac6ec1c/'
    for f in [base+'scratchpad/rep/worlds-backup-2026-12-13 (1).json','/mnt/user-data/attachments/934378a7-3e0c-5772-bd15-95f9eac6ec1c/4f183dae-iws-everything-2026-12-14.json']:
        try:
            pg.set_input_files('input[type=file]',f); pg.wait_for_selector('text=Imported',timeout=5000); print('imported', f[-30:])
        except Exception as e: print('import fail', f[-30:], str(e)[:80])
    pg.click('nav button:has-text("Worlds")'); cards=pg.locator('.card .t').all_inner_texts(); print('WORLDS',cards)
    for t in cards:
        if 'Ridge' in t:
            pg.click(f'.card .t:has-text("{t}")'); pg.wait_for_selector('.turn'); pg.click('button:has-text("Status")'); pg.wait_for_selector('.sheet'); print('OLD NOW:', pg.inner_text('.sheet').replace('\n',' | ')[:350]); pg.screenshot(path='p_old_status.png'); break
    print('ERRORS',errs); print('CALLS',len(calls))
    b.close()
