"""Use the selected scenario information for calendar defaults and export checks."""


def replace(source, old, new):
    if source.count(old) != 1:
        raise ValueError("找不到唯一的日历或事件计数接入位置 · " + old[:100])
    return source.replace(old, new)


def patch_host(source):
    source = replace(source, " let origin='';", " let manualOrigin='';")
    source = replace(source, " function windowNote(a,b,anchor=origin){",
                     " function windowNote(a,b,anchor=effectiveOrigin()){")
    source = replace(source,
                     " return {day,valid,fmt,tick,fromKey,windowNote,get origin(){return origin},setOrigin(value){origin=valid(value||'')}};",
                     """ function scenarioOrigin(){return api('events')?.scenarioCalendarDate?.() || ''}
 function effectiveOrigin(){return manualOrigin || scenarioOrigin()}
 function nativeWindowIntersects(a,b,previous,current){
  return !!a&&day(a)<=current&&(!b||day(a)<=day(b)&&day(b)>previous);
 }
 function nativeWindowNote(a,b,anchor=effectiveOrigin()){
  try{valid(a);valid(b)}catch(error){return error.message}
  if(a&&b&&day(a)>day(b))return '开始日期晚于截止日期';
  if(b&&anchor&&day(b)<day(anchor))return '截止日期 '+b+' 早于剧本开局 '+anchor;
  return '';
 }
 function nativeWindowMessage(a,b){
  const anchor=effectiveOrigin(),warning=nativeWindowNote(a,b,anchor);
  if(warning)return warning;
  if(!a)return '未填开始日期时，事件可由国策或其他事件直接投递。';
  if(!anchor)return '相邻回合之间与日期窗口重叠时核对事件资格。';
  return '首次核对回合为 '+fmt(tick(day(anchor),day(a)))+'，仍需满足真实战局条件。';
 }
 return {day,valid,fmt,tick,fromKey,windowNote,nativeWindowIntersects,nativeWindowNote,nativeWindowMessage,
  get origin(){return effectiveOrigin()},
  get scenarioOrigin(){return scenarioOrigin()},get manualOrigin(){return manualOrigin},
  setOrigin(value){manualOrigin=valid(value||'')}};""")
    source = replace(source,
                     " p.textContent='填写游戏开局显示的日期，以此推算每三天的回合日期。此设置仅供制作台检查和试跑，随本地草稿保存。';",
                     """ const opening=gameCalendar.scenarioOrigin;
 p.textContent=(opening?'剧本开局日期为 '+opening+'。':'剧本没有可用于编辑器日历的开局日期。')+
  '可手工校准每三天的回合检查和试跑日期。手工值随本地草稿保存。';
 button(d,'使用剧本开局日期',()=>{gameCalendar.setOrigin('');touch(frames[tab].contentWindow);d.close();after?.()});""")
    source = source.replace("calendarOrigin:gameCalendar.origin", "manualCalendarOrigin:gameCalendar.manualOrigin")
    return replace(source, " gameCalendar.setOrigin(restoring?s.calendarOrigin||'':'');",
                   " gameCalendar.setOrigin(restoring?s.manualCalendarOrigin??s.calendarOrigin??'':'');")


def patch_frame(source, key):
    source = source.replace("cal.origin||'1936-01-01'", "cal.origin")
    source = source.replace("cal.setOrigin('');", "if(!projectScope)cal.setOrigin('');")
    source = replace(source, "const attempt=cal.tick(epoch,due);if(until&&attempt>day(until)){say('窗口已错过：截止 '+until+'，下一次可检查日期为 '+fmt(attempt)+'。');next();return}clock=attempt;",
                     """const ordinary=e&&!templateId(e)&&!job.direct;
 if(ordinary&&!since){say('缺少开始日期，日历不会核对这条事件。可试跑直接投递它的国策。');next();return}
 const attempt=cal.tick(epoch,due);if(until&&attempt>day(until)){
  const previous=attempt===epoch?epoch-1:attempt-3;
  if(!ordinary||!cal.nativeWindowIntersects(since,until,previous,attempt)){
   say('窗口已错过：截止 '+until+'，下一次可检查日期为 '+fmt(attempt)+'。');next();return;
  }
 }
 if(ordinary)say('本回合核对该事件的日期资格，仍需满足真实战局条件。');
 clock=attempt;""")
    if key != "events":
        return source
    source = replace(source, "function dates(p,start,end,commit){", "function dates(p,start,end,commit,ordinary=false){")
    source = replace(source, "note.textContent=cal.windowNote(a.value,b.value)||''",
                     "note.textContent=ordinary?cal.nativeWindowMessage(a.value,b.value):cal.windowNote(a.value,b.value)")
    source = replace(source, "datePut(get(e,'eventDate_Until'),b)});", "datePut(get(e,'eventDate_Until'),b)},!templateId(e));")
    source = replace(source, "const warning=cal.windowNote(a,b);if(warning)check(warning)",
                     "const warning=templateId(e)?cal.windowNote(a,b):cal.nativeWindowNote(a,b);if(warning)check(warning)")
    source = replace(source, "addEvent(next,first.value.trim(),0,'1936-01-01')",
                     "addEvent(next,first.value.trim(),0,projectScope?cal.origin:'')")
    source = replace(source, " if(!backup&&hasScope())await studioBaselines(z,selected,map,tag,copy);",
                     """ if(!backup&&hasScope()){
  studioSynchronizeEventSummary(z,selected,snaps,map,tag,copy);
  await studioBaselines(z,selected,map,tag,copy);
 }""")
    return replace(source, "</script></html>", """projectAPI.scenarioCalendarDate=studioScenarioCalendarDate;
projectAPI.fullScenarioExport=studioFullScenarioExport;
</script></html>""")
