package com.zoho.waf.agent.http;

import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.core.attack.AttackMeta;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;

public abstract class AbstractStatusTracker implements WAFStatusTracker {
   private WAFStatus status = WAFStatus.allowed;
   private Collection<AttackMeta> blockedAttacks;
   private Collection<AttackMeta> suspectedAttacks;
   private Collection<AttackMeta> alloweddAttacks;

   @Override
   public void blocked() {
      this.status = WAFStatus.blocked;
   }

   @Override
   public void blocked(AttackMeta blockedAttack) {
      if (this.blockedAttacks == null) {
         this.blockedAttacks = new ArrayList<>();
         this.status = WAFStatus.blocked;
      }

      this.blockedAttacks.add(blockedAttack);
   }

   @Override
   public void suspected(AttackMeta suspectedAttack) {
      if (this.suspectedAttacks == null) {
         this.suspectedAttacks = new ArrayList<>();
         if (this.status != WAFStatus.blocked) {
            this.status = WAFStatus.suspected;
         }
      }

      this.suspectedAttacks.add(suspectedAttack);
   }

   @Override
   public void allowed(AttackMeta allowedAttack) {
      if (this.alloweddAttacks == null) {
         this.alloweddAttacks = new ArrayList<>();
         if (this.status != WAFStatus.blocked) {
            this.status = WAFStatus.allowed;
         }
      }

      this.alloweddAttacks.add(allowedAttack);
   }

   public void status(WAFStatus status, AttackMeta... attacks) {
      this.status = status;
      if (this.status == WAFStatus.blocked) {
         this.blockedAttacks = Arrays.asList(attacks);
      } else if (this.status == WAFStatus.suspected) {
         this.suspectedAttacks = Arrays.asList(attacks);
      } else if (this.status == WAFStatus.allowed) {
         this.alloweddAttacks = Arrays.asList(attacks);
      }
   }

   @Override
   public Collection<AttackMeta> getBlockedAttacks() {
      return this.blockedAttacks;
   }

   @Override
   public Collection<AttackMeta> getSuspectedAttacks() {
      return this.suspectedAttacks;
   }

   @Override
   public Collection<AttackMeta> getAlloweddAttacks() {
      return this.alloweddAttacks;
   }

   @Override
   public WAFStatus getTrackedStatus() {
      return this.status;
   }
}
