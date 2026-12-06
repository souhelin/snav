// Debug emulator-test APK only. Never shipped in a normal debug or release APK.
async function probe() {
  if (!location.hash.startsWith("#snav-etp=")) return;
  const request = JSON.parse(decodeURIComponent(location.hash.substring(10)));
  if (!/^snav_etp_[a-f0-9]+$/.test(request.key)) return;
  if (request.op === "frame") {
    const frame = document.createElement("iframe");
    frame.src = "https://example.org/#snav-etp=" + encodeURIComponent(JSON.stringify({...request, op: "cookie"}));
    document.body.append(frame);
    return; // The child reports through the same session's native message delegate.
  }
  const result = {id: request.id, gpc: navigator.globalPrivacyControl === true};
  if (request.op === "tracker") {
    const script = document.createElement("script");
    // Built into Gecko 161's moztest-track-simple (LookupCache.cpp).
    // Must be cross-site to all fixture documents; example.com subdomains are first-party there.
    script.src = "https://itisatracker.org/tracker.js";
    script.onload = script.onerror = () => {
      browser.runtime.sendNativeMessage("snavTrackingFixture", result);
      script.remove();
    };
    document.body.append(script);
    return;
  }
  if (request.write === "clear") document.cookie = request.key + "=;Max-Age=0;SameSite=None;Secure;Path=/";
  else if (request.write != null) document.cookie = request.key + "=" + request.write + ";SameSite=None;Secure;Path=/";
  const entry = document.cookie.split("; ").find(x => x.startsWith(request.key + "="));
  result.cookie = entry ? entry.substring(request.key.length + 1) : null;
  await browser.runtime.sendNativeMessage("snavTrackingFixture", result);
}
addEventListener("hashchange", probe);
probe();
