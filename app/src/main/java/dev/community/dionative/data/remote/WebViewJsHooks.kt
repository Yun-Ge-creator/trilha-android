package dev.community.dionative.data.remote

/**
 * JavaScript snippets injected into authenticated DIO WebViews for:
 * 1. Capturing Bearer/JWT tokens from localStorage, sessionStorage, or Authorization headers.
 * 2. Hooking window.fetch and XMLHttpRequest in the Diagnostics / API Inspector screen.
 * 3. Scraping module titles, lesson titles, and embedded YouTube iframe IDs from the DOM.
 */
object WebViewJsHooks {

    /**
     * Captures JWT/Bearer tokens from storage and outgoing request headers during login.
     * Calls window.DioSessionBridge.onTokenCaptured(token) and onUserDetected(name).
     */
    val AUTH_TOKEN_CAPTURE_SCRIPT: String = """
        (function() {
            if (window.__dioAuthHookInstalled) return;
            window.__dioAuthHookInstalled = true;

            function looksLikeJwt(val) {
                return typeof val === 'string' && /^eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(val.trim());
            }

            function reportToken(raw) {
                if (!raw || typeof raw !== 'string') return;
                var cleaned = raw.replace(/^Bearer\s+/i, '').trim();
                if (cleaned.length >= 24 && window.DioSessionBridge && window.DioSessionBridge.onTokenCaptured) {
                    window.DioSessionBridge.onTokenCaptured(cleaned);
                }
            }

            function scanStorage(storage) {
                if (!storage) return;
                try {
                    for (var i = 0; i < storage.length; i++) {
                        var key = storage.key(i) || '';
                        var val = storage.getItem(key) || '';
                        if (looksLikeJwt(val)) {
                            reportToken(val);
                            continue;
                        }
                        if (/token|auth|jwt|access/i.test(key) && val.length > 20) {
                            try {
                                var parsed = JSON.parse(val);
                                var candidate = parsed.access_token || parsed.accessToken || parsed.token || parsed.jwt;
                                if (candidate) reportToken(candidate);
                                var user = parsed.user && (parsed.user.name || parsed.user.fullName || parsed.user.username);
                                if (user && window.DioSessionBridge && window.DioSessionBridge.onUserDetected) {
                                    window.DioSessionBridge.onUserDetected(String(user));
                                }
                            } catch (e) {
                                if (val.length > 30 && val.indexOf(' ') === -1) reportToken(val);
                            }
                        }
                    }
                } catch (e) {}
            }

            // Hook fetch Authorization header
            if (typeof window.fetch === 'function') {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                    try {
                        if (init && init.headers) {
                            var h = init.headers;
                            if (typeof h.get === 'function') {
                                var auth = h.get('Authorization') || h.get('authorization');
                                if (auth) reportToken(auth);
                            } else {
                                var auth2 = h['Authorization'] || h['authorization'];
                                if (auth2) reportToken(auth2);
                            }
                        }
                    } catch (e) {}
                    return origFetch.apply(this, arguments);
                };
            }

            // Hook XHR setRequestHeader
            if (window.XMLHttpRequest && XMLHttpRequest.prototype) {
                var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;
                XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
                    if (name && name.toLowerCase() === 'authorization' && value) {
                        reportToken(String(value));
                    }
                    return origSetHeader.apply(this, arguments);
                };
            }

            scanStorage(window.localStorage);
            scanStorage(window.sessionStorage);
            setInterval(function() {
                scanStorage(window.localStorage);
                scanStorage(window.sessionStorage);
            }, 2500);
        })();
    """.trimIndent()

    /**
     * Hooks window.fetch and XMLHttpRequest to stream real API URLs and JSON payloads
     * to window.DioInspectorBridge.onApiResponse(method, url, status, body, source).
     */
    val API_INSPECTOR_HOOK_SCRIPT: String = """
        (function() {
            if (window.__dioApiInspectorInstalled) return;
            window.__dioApiInspectorInstalled = true;

            function shouldCapture(url, contentType, body) {
                if (!url) return false;
                var lowerUrl = String(url).toLowerCase();
                if (/\.(png|jpg|jpeg|gif|svg|webp|woff2?|ttf|css|ico)(\?|$)/.test(lowerUrl)) return false;
                var ct = (contentType || '').toLowerCase();
                if (ct.indexOf('json') !== -1) return true;
                var trimmed = (body || '').trim();
                return trimmed.startsWith('{') || trimmed.startsWith('[');
            }

            function emit(method, url, status, body, source) {
                if (window.DioInspectorBridge && window.DioInspectorBridge.onApiResponse) {
                    window.DioInspectorBridge.onApiResponse(
                        String(method || 'GET'),
                        String(url || ''),
                        Number(status || 0),
                        String(body || '').slice(0, 32000),
                        String(source || 'fetch')
                    );
                }
            }

            if (typeof window.fetch === 'function') {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                    var method = (init && init.method) || (input && input.method) || 'GET';
                    var reqUrl = typeof input === 'string' ? input : (input && input.url) || '';
                    return origFetch.apply(this, arguments).then(function(response) {
                        try {
                            var clone = response.clone();
                            var ct = clone.headers ? (clone.headers.get('content-type') || '') : '';
                            clone.text().then(function(text) {
                                if (shouldCapture(reqUrl, ct, text)) {
                                    emit(method, reqUrl, response.status, text, 'fetch');
                                }
                            }).catch(function() {});
                        } catch (e) {}
                        return response;
                    });
                };
            }

            if (window.XMLHttpRequest && XMLHttpRequest.prototype) {
                var origOpen = XMLHttpRequest.prototype.open;
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.open = function(method, url) {
                    this.__dioMethod = method;
                    this.__dioUrl = url;
                    return origOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function() {
                    this.addEventListener('load', function() {
                        try {
                            var ct = this.getResponseHeader('content-type') || '';
                            var text = typeof this.responseText === 'string' ? this.responseText : '';
                            if (shouldCapture(this.__dioUrl, ct, text)) {
                                emit(this.__dioMethod || 'GET', this.__dioUrl || '', this.status, text, 'xhr');
                            }
                        } catch (e) {}
                    });
                    return origSend.apply(this, arguments);
                };
            }
        })();
    """.trimIndent()

    /**
     * Extracts module headings, lesson titles, and embedded YouTube iframe IDs from the
     * currently rendered authenticated DIO DOM and returns a JSON string.
     */
    val DOM_SCRAPER_SCRIPT: String = """
        (function() {
            function uniqueNonEmpty(arr) {
                var seen = {};
                var out = [];
                for (var i = 0; i < arr.length; i++) {
                    var v = String(arr[i] || '').replace(/\s+/g, ' ').trim();
                    if (v.length >= 3 && !seen[v]) {
                        seen[v] = true;
                        out.push(v);
                    }
                }
                return out;
            }

            function extractYtId(url) {
                if (!url) return null;
                var m = String(url).match(/(?:youtube(?:-nocookie)?\.com\/(?:embed\/|watch\?v=|shorts\/|live\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/);
                return m ? m[1] : null;
            }

            var modules = [];
            var modNodes = document.querySelectorAll('h1, h2, h3, [class*="module" i], [class*="section" i]');
            for (var i = 0; i < modNodes.length && modules.length < 30; i++) {
                var txt = (modNodes[i].innerText || '').trim();
                if (txt.length >= 4 && txt.length <= 120) modules.push(txt);
            }

            var lessons = [];
            var lesNodes = document.querySelectorAll('a[href*="lesson" i], a[href*="class" i], a[href*="course" i], li button, [class*="lesson" i]');
            for (var j = 0; j < lesNodes.length && lessons.length < 60; j++) {
                var ltxt = (lesNodes[j].innerText || '').trim();
                if (ltxt.length >= 4 && ltxt.length <= 140) lessons.push(ltxt);
            }

            var ytIds = [];
            var iframes = document.querySelectorAll('iframe');
            for (var k = 0; k < iframes.length; k++) {
                var src = iframes[k].getAttribute('src') || iframes[k].src || iframes[k].getAttribute('data-src');
                var id = extractYtId(src);
                if (id) ytIds.push(id);
            }

            return JSON.stringify({
                pageUrl: window.location.href,
                pageTitle: document.title || 'DIO.me',
                moduleTitles: uniqueNonEmpty(modules).slice(0, 12),
                lessonTitles: uniqueNonEmpty(lessons).slice(0, 25),
                youtubeVideoIds: uniqueNonEmpty(ytIds)
            });
        })();
    """.trimIndent()
}
