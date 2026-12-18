"use strict";

// Live runtime state controlled by Kotlin GeckoEngineManager via native messaging
let proxyConfig = {
  mode: "direct", // "direct" | "socks" | "http"
  host: "",
  port: 0,
  proxyDNS: true
};

let privacyState = {
  httpsOnly: true,
  adBlocking: true,
  trackerBlocking: true,
  cnameDefense: true,
  urlParamStripping: true,
  referrerTrimming: true,
  headerSpoofing: true,
  torEnabled: false,
  userAgent: "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0",
  acceptLanguage: "en-US,en;q=0.5"
};

let blockedAdDomains = new Set([
  "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
  "ads.google.com", "pagead2.googlesyndication.com", "adnxs.com", "adsrvr.org",
  "amazon-adsystem.com", "criteo.com", "criteo.net", "outbrain.com", "taboola.com",
  "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com", "moatads.com",
  "adsafeprotected.com", "media.net", "yieldmo.com", "sharethrough.com", "teads.tv",
  "popads.net", "propellerads.com", "revcontent.com", "mgid.com", "smartadserver.com",
  "adcolony.com", "applovin.com", "unityads.unity3d.com", "vungle.com", "inmobi.com"
]);

let blockedTrackerDomains = new Set([
  "google-analytics.com", "googletagmanager.com", "analytics.google.com", "stats.g.doubleclick.net",
  "connect.facebook.net", "pixel.facebook.com", "tr.snapchat.com", "analytics.tiktok.com",
  "bat.bing.com", "clarity.ms", "hotjar.com", "fullstory.com", "mixpanel.com",
  "segment.io", "segment.com", "amplitude.com", "heap.io", "heapanalytics.com",
  "newrelic.com", "nr-data.net", "sentry.io", "bugsnag.com", "scorecardresearch.com",
  "quantserve.com", "chartbeat.com", "chartbeat.net", "omtrdc.net", "demdex.net",
  "everesttech.net", "krxd.net", "bluekai.com", "rlcdn.com", "tapad.com",
  "branch.io", "appsflyer.com", "adjust.com", "kochava.com", "singular.net"
]);

let cnameCloakedSubdomains = new Set([
  "smetrics.", "metrics.", "om.", "omniture.", "trk.", "track.", "tracking.",
  "pixel.", "telemetry.", "beacon.", "collect.", "eulerian.", "at-o.net",
  "pardot.", "mktoweb.", "adobedtm.", "2o7.net", "dnsdelegation.io"
]);

const TRACKING_PARAMS = [
  "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
  "utm_cid", "utm_reader", "utm_name", "utm_social", "utm_social-type",
  "fbclid", "gclid", "dclid", "gbraid", "wbraid", "mc_eid", "mc_cid",
  "igshid", "msclkid", "yclid", "_hsenc", "_hsmi", "mkt_tok", "spm",
  "ref_src", "ref_url", "oly_anon_id", "oly_enc_id", "vero_id", "wickedid", "si"
];

let nativePort = null;

function connectNativeBridge() {
  try {
    nativePort = browser.runtime.connectNative("veil_bridge");
    nativePort.onMessage.addListener((message) => {
      if (!message || typeof message !== "object") return;
      if (message.type === "updateProxy") {
        proxyConfig = {
          mode: message.mode || "direct",
          host: message.host || "",
          port: Number(message.port) || 0,
          proxyDNS: message.proxyDNS !== false
        };
      } else if (message.type === "updatePrivacy") {
        privacyState = Object.assign({}, privacyState, message.config || {});
        applyWebExtensionPrivacyApis();
      } else if (message.type === "updateBlocklists") {
        if (Array.isArray(message.ads)) blockedAdDomains = new Set(message.ads);
        if (Array.isArray(message.trackers)) blockedTrackerDomains = new Set(message.trackers);
      }
    });
    nativePort.onDisconnect.addListener(() => {
      nativePort = null;
    });
  } catch (e) {
    // Bridge unavailable outside GeckoView native session
  }
}

function notifyKotlin(eventType, payload) {
  if (!nativePort) return;
  try {
    nativePort.postMessage(Object.assign({ type: eventType }, payload));
  } catch (e) {
    // Ignore transient disconnect
  }
}

function applyWebExtensionPrivacyApis() {
  try {
    if (browser.privacy && browser.privacy.network) {
      if (browser.privacy.network.peerConnectionEnabled) {
        browser.privacy.network.peerConnectionEnabled.set({ value: false }).catch(() => {});
      }
      if (browser.privacy.network.webRTCIPHandlingPolicy) {
        browser.privacy.network.webRTCIPHandlingPolicy.set({
          value: "disable_non_proxied_udp"
        }).catch(() => {});
      }
    }
  } catch (e) {
    // Best-effort defense in depth alongside Gecko prefs
  }
}

function matchesDomainSet(hostname, domainSet) {
  const lower = hostname.toLowerCase();
  if (domainSet.has(lower)) return true;
  const parts = lower.split(".");
  for (let i = 1; i < parts.length - 1; i++) {
    const candidate = parts.slice(i).join(".");
    if (domainSet.has(candidate)) return true;
  }
  return false;
}

function isCnameCloaked(hostname) {
  const lower = hostname.toLowerCase();
  for (const prefix of cnameCloakedSubdomains) {
    if (lower.startsWith(prefix) || lower.includes("." + prefix) || lower.endsWith(prefix)) {
      return true;
    }
  }
  return false;
}

// 1. Live Zero-Restart Proxy & Tor Onion Routing
if (browser.proxy && browser.proxy.onRequest) {
  browser.proxy.onRequest.addListener(
    (requestInfo) => {
      if (proxyConfig.mode === "socks" && proxyConfig.host && proxyConfig.port > 0) {
        return {
          type: "socks",
          host: proxyConfig.host,
          port: proxyConfig.port,
          proxyDNS: proxyConfig.proxyDNS
        };
      }
      if (proxyConfig.mode === "http" && proxyConfig.host && proxyConfig.port > 0) {
        return {
          type: "http",
          host: proxyConfig.host,
          port: proxyConfig.port
        };
      }
      return { type: "direct" };
    },
    { urls: ["<all_urls>"] }
  );
}

// 2. Ad Blocking, Tracker Blocking, CNAME Cloaking Defense, HTTPS-Only, and URL Tracking Param Stripping
if (browser.webRequest && browser.webRequest.onBeforeRequest) {
  browser.webRequest.onBeforeRequest.addListener(
    (details) => {
      let parsed;
      try {
        parsed = new URL(details.url);
      } catch (e) {
        return {};
      }

      const host = parsed.hostname.toLowerCase();
      const isOnion = host.endsWith(".onion");

      // Block .onion attempts if Tor mode is disabled
      if (isOnion && !privacyState.torEnabled) {
        return { cancel: true };
      }

      // Ad & Tracker & CNAME blocking on subresources
      if (details.type !== "main_frame") {
        if (privacyState.adBlocking && matchesDomainSet(host, blockedAdDomains)) {
          notifyKotlin("blocked", { kind: "ad", host: host });
          return { cancel: true };
        }
        if (privacyState.trackerBlocking && matchesDomainSet(host, blockedTrackerDomains)) {
          notifyKotlin("blocked", { kind: "tracker", host: host });
          return { cancel: true };
        }
        if (privacyState.cnameDefense && isCnameCloaked(host)) {
          notifyKotlin("blocked", { kind: "tracker", host: host });
          return { cancel: true };
        }
      }

      // HTTPS-Only upgrade (non-.onion clearnet)
      let modified = false;
      if (privacyState.httpsOnly && !isOnion && parsed.protocol === "http:" && host !== "127.0.0.1" && host !== "localhost") {
        parsed.protocol = "https:";
        modified = true;
      }

      // URL Tracking Parameter Stripping
      if (privacyState.urlParamStripping && parsed.search) {
        let stripped = 0;
        const keys = Array.from(parsed.searchParams.keys());
        for (const k of keys) {
          const lk = k.toLowerCase();
          if (lk.startsWith("utm_") || TRACKING_PARAMS.includes(lk)) {
            parsed.searchParams.delete(k);
            stripped++;
          }
        }
        if (stripped > 0) {
          modified = true;
          notifyKotlin("stripped", { count: stripped });
        }
      }

      if (modified) {
        return { redirectUrl: parsed.toString() };
      }
      return {};
    },
    { urls: ["<all_urls>"] },
    ["blocking"]
  );
}

// 3. User-Agent Spoofing, Accept-Language Spoofing, and Cross-Origin Referer Trimming
if (browser.webRequest && browser.webRequest.onBeforeSendHeaders) {
  browser.webRequest.onBeforeSendHeaders.addListener(
    (details) => {
      if (!details.requestHeaders) return {};
      let targetHost = "";
      try {
        targetHost = new URL(details.url).hostname.toLowerCase();
      } catch (e) {
        targetHost = "";
      }

      const headers = [];
      let hasAcceptLang = false;

      for (const header of details.requestHeaders) {
        const name = header.name.toLowerCase();

        if (privacyState.headerSpoofing && name === "user-agent") {
          headers.push({ name: header.name, value: privacyState.userAgent });
          continue;
        }

        if (privacyState.headerSpoofing && name === "accept-language") {
          headers.push({ name: header.name, value: privacyState.acceptLanguage });
          hasAcceptLang = true;
          continue;
        }

        // Strict Referer XOriginPolicy = 2 (strip cross-origin referer entirely)
        if (privacyState.referrerTrimming && name === "referer" && header.value) {
          try {
            const refHost = new URL(header.value).hostname.toLowerCase();
            if (refHost !== targetHost) {
              continue; // Drop cross-origin referer
            }
          } catch (e) {
            continue;
          }
        }

        // Strip Client Hints headers to prevent hardware/OS fingerprinting
        if (privacyState.headerSpoofing && name.startsWith("sec-ch-ua")) {
          continue;
        }

        headers.push(header);
      }

      if (privacyState.headerSpoofing && !hasAcceptLang) {
        headers.push({ name: "Accept-Language", value: privacyState.acceptLanguage });
      }

      return { requestHeaders: headers };
    },
    { urls: ["<all_urls>"] },
    ["blocking", "requestHeaders"]
  );
}

connectNativeBridge();
applyWebExtensionPrivacyApis();
