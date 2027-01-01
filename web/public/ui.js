(() => {
  const canvas = document.querySelector('#game');
  const ctx = canvas.getContext('2d');
  const overlay = document.querySelector('#overlay');
  const directions = [[0,-1],[1,0],[0,1],[-1,0]];
  const glyphs = {
    APPLE:'🍎', CHERRY:'🍒', BANANA:'🍌', STRAWBERRY:'🍓', WATERMELON:'🍉',
    GHOST:'👻', SHIELD:'🛡️', SLOW:'⌛', TURBO:'⚡', MAGNET:'🧲', SHRINK:'💗',
    MYSTERY:'🌈', THORN:'🌵', BOMB:'💣', POISON:'☠️', SPIKE_BALL:'🪨',
    MOUSE:'🐭', BUTTERFLY:'🦋', STAR:'⭐'
  };
  const labels = {READY:'آماده‌ای؟', PAUSED:'بازی متوقف شد', STAGE_CLEAR:'مرحله تمام شد!', GAME_OVER:'بازی تمام شد'};
  const actions = {READY:'شروع بازی', PAUSED:'ادامه', STAGE_CLEAR:'مرحله بعد', GAME_OVER:'شروع دوباره'};
  const stageSelect = document.querySelector('#stageSelect');
  let thirdPerson = true;
  let previousState = '';
  let lastTime = 0;
  let pointerStart = null;
  let state;
  const fa = number => Math.round(number).toLocaleString('fa-IR');
  const wrapDelta = (value, size) => value - Math.round(value / size) * size;

  function updateStages(unlocked) {
    if (Number(stageSelect.dataset.unlocked) === unlocked) return;
    stageSelect.replaceChildren();
    for (let i = 1; i <= 20; i++) {
      const option = new Option(fa(i), i);
      option.disabled = i > unlocked;
      stageSelect.add(option);
    }
    stageSelect.dataset.unlocked = unlocked;
  }
  function unlocked() {
    try { return Math.min(20, Math.max(1, Number(localStorage.getItem('marestan-stage')) || 1)); }
    catch { return 1; }
  }
  function saveStage(number) {
    try { localStorage.setItem('marestan-stage', Math.max(unlocked(), number)); } catch {}
  }
  function updateHud() {
    document.querySelector('#stage').textContent = fa(state.stage);
    document.querySelector('#score').textContent = fa(state.score);
    document.querySelector('#length').textContent = fa(state.length);
    const seconds = Math.max(0, Math.ceil(state.time));
    document.querySelector('#time').textContent = fa(Math.floor(seconds / 60)) + ':' +
      String(seconds % 60).padStart(2,'0').replace(/\d/g, d => '۰۱۲۳۴۵۶۷۸۹'[d]);
    if (state.state !== previousState) {
      overlay.hidden = state.state === 'PLAYING';
      if (!overlay.hidden) {
        document.querySelector('#message').textContent = labels[state.state];
        document.querySelector('#action').textContent = actions[state.state];
        document.querySelector('#hint').textContent = state.state === 'GAME_OVER'
          ? 'امتیاز شما ' + fa(state.score) : 'خوراکی‌ها را بگیر و از برخورد با بدنت دوری کن.';
      }
      if (state.state === 'STAGE_CLEAR') saveStage(Math.min(20, state.stage + 1));
      updateStages(unlocked());
      stageSelect.value = state.stage;
      previousState = state.state;
    }
  }
  function project(x, y, unwrapped = false) {
    if (!thirdPerson) {
      const scale = Math.min(canvas.clientWidth / state.cols, canvas.clientHeight / state.rows);
      return [(canvas.clientWidth - state.cols * scale) / 2 + x * scale,
        (canvas.clientHeight - state.rows * scale) / 2 + y * scale];
    }
    const head = state.body[0];
    const dx = unwrapped ? x - head[0] - .5 : wrapDelta(x - head[0] - .5, state.cols);
    const dy = unwrapped ? y - head[1] - .5 : wrapDelta(y - head[1] - .5, state.rows);
    const [fx,fy] = directions[state.direction];
    const right = dx * -fy + dy * fx;
    const depth = dx * fx + dy * fy;
    const scale = Math.min(canvas.clientWidth / 13, canvas.clientHeight / 13);
    const perspective = Math.max(.38, 1 + depth * .065);
    return [canvas.clientWidth / 2 + right * scale / perspective,
      canvas.clientHeight * .74 - depth * scale * .8 / perspective];
  }
  function tile(x, y) {
    const points = [project(x,y,true), project(x+1,y,true), project(x+1,y+1,true), project(x,y+1,true)];
    if (points.some(p => !Number.isFinite(p[0]))) return;
    ctx.beginPath();
    points.forEach(([px,py], i) => i ? ctx.lineTo(px,py) : ctx.moveTo(px,py));
    ctx.closePath();
    ctx.fillStyle = (x+y)%2 ? '#373956' : '#414462';
    ctx.fill();
    ctx.strokeStyle = '#515674'; ctx.lineWidth = .7; ctx.stroke();
  }
  function orb(x, y, color, size, symbol) {
    const p = project(x+.5,y+.5);
    const edge = project(x+1,y+.5);
    const radius = Math.max(2, Math.hypot(edge[0]-p[0],edge[1]-p[1]) * size * 2);
    if (p[0] < -radius || p[0] > canvas.clientWidth+radius || p[1] < -radius || p[1] > canvas.clientHeight+radius) return;
    ctx.beginPath(); ctx.ellipse(p[0],p[1]+radius*.48,radius*.95,radius*.36,0,0,Math.PI*2);
    ctx.fillStyle='#14142888';ctx.fill();
    const gradient=ctx.createRadialGradient(p[0]-radius*.35,p[1]-radius*.4,1,p[0],p[1],radius);
    gradient.addColorStop(0,'#fff5ce');gradient.addColorStop(.38,color);gradient.addColorStop(1,'#22203b');
    ctx.fillStyle=gradient;ctx.beginPath();ctx.arc(p[0],p[1],radius,0,Math.PI*2);ctx.fill();
    if (symbol) {
      ctx.font = Math.max(10,radius*1.55)+'px sans-serif';
      ctx.textAlign='center';ctx.textBaseline='middle';ctx.fillText(symbol,p[0],p[1]);
    }
  }
  function draw() {
    const width=canvas.clientWidth, height=canvas.clientHeight;
    const ratio=Math.min(2,window.devicePixelRatio || 1);
    if (canvas.width!==Math.round(width*ratio) || canvas.height!==Math.round(height*ratio)) {
      canvas.width=Math.round(width*ratio);canvas.height=Math.round(height*ratio);
    }
    ctx.setTransform(ratio,0,0,ratio,0,0);
    const sky=ctx.createLinearGradient(0,0,0,height);
    sky.addColorStop(0,'#20254a');sky.addColorStop(1,'#101322');
    ctx.fillStyle=sky;ctx.fillRect(0,0,width,height);
    if (thirdPerson) {
      // Draw a local patch of the wrapping board in camera coordinates.
      const head=state.body[0], [fx,fy]=directions[state.direction];
      for (let depth=27;depth>=-5;depth--) {
        for (let side=-23;side<=23;side++) {
          const x=head[0]+side*(-fy)+depth*fx;
          const y=head[1]+side*fx+depth*fy;
          tile(x,y);
        }
      }
    } else {
      for (let y=0;y<state.rows;y++) for (let x=0;x<state.cols;x++) tile(x,y);
    }
    state.walls.forEach(([x,y])=>orb(x,y,'#b76765',.38,'🪨'));
    [state.food,state.bonus,...state.items].filter(Boolean).forEach(item=>{
      orb(item.cell[0],item.cell[1],'#d98447',.38,glyphs[item.type] || '🍎');
    });
    if (state.badger) orb(...state.badger,'#9b8b82',.44,'🦡');
    [...state.rival].reverse().forEach(([x,y],i)=>orb(x,y,'#d9444b',.42,i===state.rival.length-1?'🐍':null));
    [...state.body].reverse().forEach(([x,y],i)=>orb(x,y,'hsl('+((i*24+40)%360)+' 80% 56%)',.44,
      i===state.body.length-1?'🐍':null));
  }
  function frame(time) {
    const dt=lastTime ? Math.min(.1,(time-lastTime)/1000) : 0;
    lastTime=time;
    if (dt) tick(dt);
    state=JSON.parse(snapshot());
    updateHud(); draw();
    requestAnimationFrame(frame);
  }
  function act() {
    if (state.state==='PAUSED') resume();
    else if (state.state==='STAGE_CLEAR') nextStage();
    else {
      if (state.state==='GAME_OVER') reset();
      start();
    }
  }
  function steer(direction) {
    if (state.state!=='PLAYING') return;
    if (thirdPerson && (direction===1 || direction===3)) {
      if (direction===1) right(); else left();
    } else if (!thirdPerson) turn(direction);
  }
  document.querySelector('#action').onclick=act;
  document.querySelector('#pause').onclick=()=> {
    if (state.state==='PLAYING') pause(); else if (state.state==='PAUSED') resume();
  };
  document.querySelector('#view').onclick=()=>{thirdPerson=!thirdPerson;};
  ['up','right','down','left'].forEach((id,i)=>document.querySelector('#'+id).onclick=()=>steer(i));
  document.querySelector('#difficulty').onchange=e=>difficulty(Number(e.target.value));
  stageSelect.onchange=e=>stage(Number(e.target.value));
  document.addEventListener('keydown',e=>{
    const keys={ArrowUp:0,w:0,ArrowRight:1,d:1,ArrowDown:2,s:2,ArrowLeft:3,a:3};
    if (e.key in keys) {e.preventDefault();steer(keys[e.key]);}
    if (e.key==='Escape' || e.key===' ') {
      e.preventDefault();
      if (state.state==='PLAYING') pause(); else act();
    }
  });
  canvas.addEventListener('pointerdown',e=>{pointerStart=[e.clientX,e.clientY];canvas.setPointerCapture(e.pointerId);});
  canvas.addEventListener('pointerup',e=>{
    if (!pointerStart) return;
    const dx=e.clientX-pointerStart[0],dy=e.clientY-pointerStart[1];
    pointerStart=null;
    if (Math.max(Math.abs(dx),Math.abs(dy))<18) return;
    steer(Math.abs(dx)>Math.abs(dy) ? (dx>0?1:3) : (dy>0?2:0));
  });
  document.addEventListener('visibilitychange',()=>{if(document.hidden && state.state==='PLAYING') pause();});
  updateStages(unlocked());
  requestAnimationFrame(frame);
})();
