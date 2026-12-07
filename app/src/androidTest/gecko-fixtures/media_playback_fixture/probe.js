// Packaged only in emulator test APKs. Fixed synthetic audio/metadata, never user data.
if (['#snav-media-fixture', '#snav-media-fixture-video'].includes(location.hash)) {
 (async () => {
  addEventListener('message', event => {
    if (event.source !== window || event.origin !== location.origin || !event.data || !event.data.snavMediaFixture) return;
    browser.runtime.sendNativeMessage('snavMediaFixture', event.data.snavMediaFixture).catch(() => {});
  });
  let videoSource = '';
  if (location.hash.endsWith('-video')) {
    const bytes = new Uint8Array(await (await fetch(browser.runtime.getURL('synthetic.webm'))).arrayBuffer());
    let binary = '';
    for (const byte of bytes) binary += String.fromCharCode(byte);
    videoSource = 'data:video/webm;base64,' + btoa(binary);
  }
  const script = document.createElement('script');
  script.textContent = '(' + function nativeMediaPageFixture(videoSource) {
    const report = state => {
      window.postMessage({snavMediaFixture: state}, location.origin);
      return Promise.resolve();
    };
 try {
  document.body.replaceChildren();
  const audio = document.createElement(videoSource ? 'video' : 'audio');
  const sampleRate = 8000, samples = sampleRate * 120;
  const wav = new ArrayBuffer(44 + samples * 2), view = new DataView(wav);
  const text = (offset, value) => [...value].forEach((c, i) => view.setUint8(offset + i, c.charCodeAt(0)));
  text(0, 'RIFF'); view.setUint32(4, 36 + samples * 2, true); text(8, 'WAVE'); text(12, 'fmt ');
  view.setUint32(16, 16, true); view.setUint16(20, 1, true); view.setUint16(22, 1, true);
  view.setUint32(24, sampleRate, true); view.setUint32(28, sampleRate * 2, true);
  view.setUint16(32, 2, true); view.setUint16(34, 16, true); text(36, 'data'); view.setUint32(40, samples * 2, true);
  for (let i = 0; i < samples; i++) view.setInt16(44 + i * 2, Math.sin(i * 440 * Math.PI * 2 / sampleRate) * 2000, true);
  audio.src = videoSource || URL.createObjectURL(new Blob([wav], {type: 'audio/wav'}));
  audio.controls = true; document.body.append(audio);
  let track = 1, next = 0, previous = 0, clicked = 0, seeks = 0, ended = 0, lastSeek = 0, playError = '', playButtonReady = false;
  const metadata = () => {
    navigator.mediaSession.metadata = new MediaMetadata({ title: `Snav test track ${track}`, artist: 'Fixture artist',
      artwork: [{src: 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAIAAAD8GO2jAAAAKklEQVR4nGNQSEigKWIYtWDUglELRi0YtWDUglELRi0YtWDUglELhooFAEpogC5nJ0scAAAAAElFTkSuQmCC', sizes:'32x32', type:'image/png'}] });
  };
  metadata();
  navigator.mediaSession.setActionHandler('play', () => audio.play());
  navigator.mediaSession.setActionHandler('pause', () => audio.pause());
  navigator.mediaSession.setActionHandler('stop', () => { audio.pause(); audio.currentTime = 0; });
  navigator.mediaSession.setActionHandler('nexttrack', () => { next++; track++; metadata(); });
  navigator.mediaSession.setActionHandler('previoustrack', () => { previous++; track--; metadata(); });
  navigator.mediaSession.setActionHandler('seekto', event => { seeks++; lastSeek = event.seekTime; audio.currentTime = event.seekTime; });
  navigator.mediaSession.setActionHandler('seekforward', () => { audio.currentTime += 10; });
  navigator.mediaSession.setActionHandler('seekbackward', () => { audio.currentTime = Math.max(0, audio.currentTime - 10); });
  const start = document.createElement('button'); start.textContent = 'Play test media';
  Object.assign(start.style, {position:'fixed', inset:'0', width:'100%', height:'100%', zIndex:'2147483647'});
  start.onclick = () => { playButtonReady = false; clicked++; audio.play().catch(error => { playError = String(error); }); start.remove(); };
  const showButton = () => {
    playButtonReady = false;
    document.body.append(start);
    requestAnimationFrame(() => requestAnimationFrame(() => { playButtonReady = true; }));
  };
  showButton();
  audio.onended = () => { ended++; showButton(); };
  setInterval(() => {
    if (Number.isFinite(audio.duration)) navigator.mediaSession.setPositionState({ duration: audio.duration,
      position: audio.currentTime, playbackRate: audio.playbackRate });
    report( { ready:true, time:audio.currentTime, paused:audio.paused,
      videoWidth:audio.videoWidth || 0, videoHeight:audio.videoHeight || 0,
      next, previous, clicked, seeks, lastSeek, ended, playError, playButtonReady, readyState:audio.readyState, mediaError:audio.error ? audio.error.code : null, duration:audio.duration }).catch(() => {});
  }, 250);
 } catch (error) {
   report( {error:String(error)}).catch(() => {});
 }
  }.toString() + ')(' + JSON.stringify(videoSource) + ');';
  document.documentElement.append(script);
  script.remove();
 })().catch(error => browser.runtime.sendNativeMessage('snavMediaFixture', {error:String(error)}));
}
