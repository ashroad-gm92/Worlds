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
    elif sysm.startswith('You are a careful archivist'):
        st['arch']=st.get('arch',0)+1; k=st['arch']
        out={"summary":"Lin Mo trains at Cloud Sect.","events":[{"ch":k*3-2,"text":"Lin Mo is tested by Elder Wu (event %d)"%k,"gap_days":10},{"ch":k*3,"text":"The sect tournament begins (event %d)"%k,"gap_days":20}],
             "people":[{"name":"Lin Mo","role":"disciple","desc":"quiet, stubborn","voice":"short sentences","relations":"Elder Wu","status":"alive"},{"name":"Elder Wu","role":"elder","desc":"strict","voice":"formal","relations":"","status":"alive"}],
             "places":[{"name":"Cloud Sect","desc":"mountain sect"}],"power":"Qi Gathering then Foundation then Core","ladder":["Qi Gathering","Foundation","Core","Nascent Soul"],"needs_note":"Foundation cultivators stop needing sleep.","secrets":[]}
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
        out={"parts":parts,"canon":{"done":[0]},"thoughts":"Fine.","beat":"Did things","mc_took_it":"He took it calmly.","twist":False}
        if a.startswith('bury'): out['items_add']=["Rusty lantern (buried)"]
        if a.startswith('climb') and len(plist)<9: out['next_up']=[]
        if a.startswith('end'): out={"parts":[{"action":"End","narration":"The world ends.","time":{"minutes":1},"check":None}],"ended":{"how":"death","note":"Taken."}}
        if 'Vance' in a: pass
    route.fulfill(status=200,content_type='application/json',body=json.dumps({"candidates":[{"content":{"parts":[{"text":json.dumps(out)}]}}]}))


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
    pg.evaluate("""localStorage.setItem('worlds.settings',JSON.stringify({brain:'gemini',geminiKey:'K',geminiModel:'gemini-3.1-flash-lite',geminiArchitect:'gemini-arch-x',worldCheck:false}))""")
    pg.reload()
    pg.click('nav button:has-text("Worlds")'); pg.click('button:has-text("New world")')
    pg.click('summary:has-text("Play inside a novel")')
    pg.set_input_files('.body input[type=file]','/tmp/nv/book.epub')
    pg.wait_for_selector('text=chapters found',timeout=15000); print('found:', pg.inner_text('#nvch >> xpath=..')[:80].replace('\n',' '))
    pg.fill('#nvch','2'); pg.press('#nvch','Tab'); pg.fill('#nvname','Side Cook')
    pg.click('button:has-text("Read the book in")'); pg.wait_for_selector('text=Ready. Tap Begin',timeout=60000)
    pg.wait_for_timeout(3000); print('status:', pg.inner_text('[role=status]'), '| arch calls', st.get('arch')); pg.screenshot(path='n_new.png')
    print('meta', pg.evaluate("JSON.stringify(JSON.parse(localStorage.getItem('worlds.novels')))"))
    pg.click('button:has-text("Begin")'); pg.wait_for_timeout(800); print('toast:', pg.evaluate("(document.querySelector('.toast')||{}).innerText"))
    try: pg.wait_for_selector('button:has-text("Begin story")',timeout=30000)
    except Exception: print('STUCK:', pg.inner_text('body')[-700:].replace('\n',' | ')); pg.screenshot(path='n_stuck.png'); print(errs); raise
    print('design step1 has novel:', 'NOVEL MODE' in st['prompts'].get('step1_1','') , '| canon levels:', 'Qi Gathering > Foundation' in st['prompts'].get('step1_1',''), '| needs note:', 'stop needing sleep' in st['prompts'].get('step1_1',''))
    pg.click('button:has-text("Begin story")'); pg.wait_for_selector('.story p.say',timeout=20000)
    print('world novel:', pg.evaluate("JSON.stringify(Object.assign({},__atlas.P.w.novel,{state:null}))"))
    pg.fill('#action','eat some bread, look around'); pg.click('button:has-text("Send")'); settle(pg)
    t=st['prompts']['turn']
    print('turn has canon due:', 'CANON DUE NOW' in t, '| cast:', 'CAST FROM THE NOVEL' in t, '| parallel:', 'ALSO IN PARALLEL' in t, '| plan rule:', 'PLAN BEFORE YOU WRITE' in open('/home/claude/worlds/worlds.html').read())
    print('novel state:', pg.evaluate("JSON.stringify(__atlas.P.w.novel.state)"), '| startDay:', pg.evaluate("__atlas.P.w.novel.startDay"))
    pg.screenshot(path='n_play.png')
    print('ERRORS',errs)
