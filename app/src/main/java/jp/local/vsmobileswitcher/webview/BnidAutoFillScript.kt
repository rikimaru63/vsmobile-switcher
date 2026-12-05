package jp.local.vsmobileswitcher.webview

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AutoFillOutcome(
    val filledEmail: Boolean = false,
    val filledPassword: Boolean = false,
    val clickedSubmit: Boolean = false,
    val blockedReason: String = "",
)

object BnidAutoFillScript {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Builds a safe JS snippet that fills Bandai Namco ID login fields (supports React/Vue controlled inputs,
     * 1-step and 2-step login forms) and optionally clicks submit ONLY when no CAPTCHA, 2FA, or login error is detected.
     */
    fun buildScript(
        email: String,
        password: String,
        autoSubmit: Boolean,
    ): String {
        val emailJson = json.encodeToString(email)
        val passJson = json.encodeToString(password)
        val submitFlag = if (autoSubmit) "true" else "false"

        return """
            (function() {
              var emailVal = $emailJson;
              var passVal = $passJson;
              var allowSubmit = $submitFlag;
              var result = { filledEmail: false, filledPassword: false, clickedSubmit: false, blockedReason: "" };

              function isVisible(el) {
                if (!el) return false;
                var style = window.getComputedStyle(el);
                if (!style || style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') return false;
                var rect = el.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
              }

              function setNativeValue(el, value) {
                var proto = Object.getPrototypeOf(el);
                var desc = Object.getOwnPropertyDescriptor(proto, 'value')
                  || Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (desc && desc.set) {
                  desc.set.call(el, value);
                } else {
                  el.value = value;
                }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                el.dispatchEvent(new Event('blur', { bubbles: true }));
              }

              var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(isVisible);
              var emailInput = null;
              var passInput = null;

              for (var i = 0; i < inputs.length; i++) {
                var inp = inputs[i];
                if (inp.disabled || inp.readOnly) continue;
                var type = (inp.type || 'text').toLowerCase();
                var name = ((inp.name || '') + ' ' + (inp.id || '') + ' ' + (inp.placeholder || '') + ' ' + (inp.autocomplete || '')).toLowerCase();
                if (!passInput && type === 'password') {
                  passInput = inp;
                } else if (!emailInput && (type === 'email' || (type === 'text' && (name.indexOf('mail') >= 0 || name.indexOf('email') >= 0 || name.indexOf('user') >= 0 || name.indexOf('login') >= 0 || name.indexOf('id') >= 0 || name.indexOf('メール') >= 0)))) {
                  emailInput = inp;
                }
              }

              // Fallback: if password exists on page and there is a visible text input before it
              if (!emailInput && passInput) {
                for (var j = 0; j < inputs.length; j++) {
                  var cand = inputs[j];
                  if (cand === passInput) break;
                  var t = (cand.type || 'text').toLowerCase();
                  if ((t === 'text' || t === 'email') && !cand.disabled && !cand.readOnly) {
                    emailInput = cand;
                    break;
                  }
                }
              }

              if (emailInput && emailVal) {
                setNativeValue(emailInput, emailVal);
                result.filledEmail = true;
              }
              if (passInput && passVal) {
                setNativeValue(passInput, passVal);
                result.filledPassword = true;
              }

              // Check "keep me logged in" checkbox if present inside the same form
              var form = (passInput && passInput.form) || (emailInput && emailInput.form) || document;
              var checkboxes = form.querySelectorAll('input[type="checkbox"]');
              for (var c = 0; c < checkboxes.length; c++) {
                var cb = checkboxes[c];
                var cbText = ((cb.name || '') + ' ' + (cb.id || '') + ' ' + ((cb.parentElement && cb.parentElement.innerText) || '')).toLowerCase();
                if (!cb.checked && (cbText.indexOf('保持') >= 0 || cbText.indexOf('自動') >= 0 || cbText.indexOf('remember') >= 0 || cbText.indexOf('keep') >= 0 || cbText.indexOf('stay') >= 0)) {
                  cb.click();
                }
              }

              if (!allowSubmit) {
                return JSON.stringify(result);
              }

              // Safety checks before auto-submit: never bypass CAPTCHA, 2FA, or retry after login error
              var bodyText = (document.body && document.body.innerText) ? document.body.innerText : '';
              var lowerBody = bodyText.toLowerCase();

              var hasCaptcha = !!document.querySelector(
                'iframe[src*="recaptcha"], iframe[src*="hcaptcha"], iframe[src*="turnstile"], iframe[src*="captcha"], .g-recaptcha, .h-captcha, .cf-turnstile, [id*="captcha"], [class*="captcha"]'
              ) || lowerBody.indexOf('私はロボットではありません') >= 0 || lowerBody.indexOf('ロボットによる操作') >= 0;

              if (hasCaptcha) {
                result.blockedReason = 'CAPTCHA';
                return JSON.stringify(result);
              }

              var hasTwoFactor = bodyText.indexOf('ワンタイムパスワード') >= 0
                || bodyText.indexOf('認証コード') >= 0
                || bodyText.indexOf('確認コード') >= 0
                || lowerBody.indexOf('verification code') >= 0
                || lowerBody.indexOf('two-factor') >= 0;

              if (hasTwoFactor && !passInput) {
                result.blockedReason = '2FA';
                return JSON.stringify(result);
              }

              var hasError = bodyText.indexOf('誤りがあります') >= 0
                || bodyText.indexOf('一致しません') >= 0
                || bodyText.indexOf('正しくありません') >= 0
                || bodyText.indexOf('ログインできません') >= 0
                || bodyText.indexOf('ロック') >= 0
                || lowerBody.indexOf('incorrect') >= 0
                || lowerBody.indexOf('invalid') >= 0;

              if (hasError) {
                result.blockedReason = 'ERROR_PRESENT';
                return JSON.stringify(result);
              }

              var readyToSubmit = (passInput && result.filledPassword && (!emailInput || result.filledEmail))
                || (!passInput && emailInput && result.filledEmail);

              if (!readyToSubmit) {
                result.blockedReason = 'INCOMPLETE';
                return JSON.stringify(result);
              }

              var submitBtn = null;
              var buttons = Array.prototype.slice.call(form.querySelectorAll('button, input[type="submit"], a[role="button"]')).filter(isVisible);
              for (var b = 0; b < buttons.length; b++) {
                var btn = buttons[b];
                if (btn.disabled) continue;
                var bType = (btn.type || '').toLowerCase();
                var bText = ((btn.innerText || btn.value || '')).trim();
                var bLower = bText.toLowerCase();
                if (bLower.indexOf('google') >= 0 || bLower.indexOf('apple') >= 0 || bLower.indexOf('line') >= 0 || bLower.indexOf('twitter') >= 0 || bLower.indexOf('新規') >= 0 || bLower.indexOf('忘れ') >= 0 || bLower.indexOf('キャンセル') >= 0) {
                  continue;
                }
                if (bType === 'submit' || bText.indexOf('ログイン') >= 0 || bText.indexOf('次へ') >= 0 || bLower === 'log in' || bLower === 'sign in' || bLower === 'next') {
                  submitBtn = btn;
                  break;
                }
              }

              if (submitBtn) {
                setTimeout(function() { submitBtn.click(); }, 180);
                result.clickedSubmit = true;
              } else {
                result.blockedReason = 'NO_BUTTON';
              }

              return JSON.stringify(result);
            })();
        """.trimIndent()
    }

    fun parseJsOutcome(rawJsResult: String?): AutoFillOutcome {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return AutoFillOutcome()
        return runCatching {
            val innerJson = json.decodeFromString<String>(rawJsResult)
            json.decodeFromString<AutoFillOutcome>(innerJson)
        }.getOrElse {
            AutoFillOutcome()
        }
    }
}
