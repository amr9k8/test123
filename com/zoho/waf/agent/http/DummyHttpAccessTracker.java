package com.zoho.waf.agent.http;

import com.zoho.waf.api.http.HttpAPIFileUpload;
import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.core.attack.AttackMeta;
import java.util.Collection;

class DummyHttpAccessTracker implements HttpAccessTracker {
   @Override
   public void trackFileUpload(HttpAPIFileUpload fileUpload) {
   }

   @Override
   public void blocked() {
   }

   @Override
   public void blocked(AttackMeta blockedAttack) {
   }

   @Override
   public void suspected(AttackMeta suspectedAttack) {
   }

   @Override
   public void allowed(AttackMeta allowedAttack) {
   }

   @Override
   public Collection<AttackMeta> getBlockedAttacks() {
      return null;
   }

   @Override
   public Collection<AttackMeta> getSuspectedAttacks() {
      return null;
   }

   @Override
   public Collection<AttackMeta> getAlloweddAttacks() {
      return null;
   }

   @Override
   public WAFStatus getTrackedStatus() {
      return null;
   }
}
