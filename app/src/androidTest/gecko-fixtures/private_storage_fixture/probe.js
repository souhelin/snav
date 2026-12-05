// Packaged only with -PsnavEmulatorTest; never part of the normal/release APK.
// Read/write actual page-origin DOM stores, not extension storage or a mock jar.
async function probe() {
  if (!location.hash.startsWith("#snav-fixture=")) return;
  const request = JSON.parse(decodeURIComponent(location.hash.substring(14)));
  if (!/^snav_fixture_[a-f0-9]+$/.test(request.key)) return;
  const k = request.key;
  const result = {id: request.id};
  try {
    if (request.write === "clear") {
      document.cookie = k + "=;Max-Age=0;Secure;SameSite=Strict;Path=/";
      localStorage.removeItem(k);
      try { await caches.delete(k); } catch (_) {}
    } else if (request.write != null) {
      document.cookie = k + "=" + request.write + ";Secure;SameSite=Strict;Path=/";
      localStorage.setItem(k, request.write);
      try { const c = await caches.open(k); await c.put("/" + k, new Response(request.write)); } catch (_) {}
    }
    const cookie = document.cookie.split("; ").find(x => x.startsWith(k + "="));
    result.cookie = cookie ? cookie.substring(k.length + 1) : null;
    result.local = localStorage.getItem(k);
    try { const c = await caches.open(k), r = await c.match("/" + k); result.cache = r ? await r.text() : null; }
    catch (e) { result.cache = "unavailable:" + e.name; }
  } catch (e) { result.error = e.name; }
  await browser.runtime.sendNativeMessage("snavPrivateFixture", result);
}
addEventListener("hashchange", probe);
probe();
