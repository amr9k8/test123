package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.api.captcha.Captcha;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.api.protection.rateLimitRule.RollingWindowRateLimitRule;

public class AgentRollingWindowHipLock extends AgentRollingWindow {
   public AgentRollingWindowHipLock(int threshold, int duration, int lockPeriod) {
      super(threshold, duration, lockPeriod);
   }

   public AgentRollingWindowHipLock(RollingWindowRateLimitRule rateLimitRule) {
      super(rateLimitRule);
   }

   @Override
   protected boolean preViolationCheck(long time) {
      return this.captcha != null ? true : super.preViolationCheck(time);
   }

   @Override
   protected void violationAction(long time) {
      super.violationAction(time);
      this.captcha = this.generateHip();
   }

   @Override
   protected void clearState() {
      super.clearState();
      this.captcha = null;
   }

   private Captcha generateHip() {
      return CaptchaProvider.generateCAPTCHA(CaptchaProvider.CAPTCHA_PROVIDER.JCAPTCHA);
   }

   @Override
   public boolean verifyHip(String userHipCode) {
      Captcha oldCaptcha = this.captcha;
      if (oldCaptcha != null) {
         CaptchaProvider captchaProvider = oldCaptcha.getCaptchaProvider();
         if (captchaProvider.verifyCaptcha(oldCaptcha, userHipCode)) {
            this.captcha = null;
            return true;
         } else {
            this.captcha = this.generateHip();
            return false;
         }
      } else {
         return true;
      }
   }

   public String getHipDigest() {
      return this.captcha.getCaptchaDigest();
   }
}
