package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.Configuration;
import java.util.HashSet;
import java.util.List;
import java.util.NavigableMap;
import java.util.Set;

public class JVMThreatStore extends AbstractThreatStore<String, Long> {
   private static volatile JVMThreatStore threatStore;

   public JVMThreatStore() {
      this.isLockRequired = false;
   }

   @Override
   public boolean isOpenLocked() {
      return true;
   }

   @Override
   public NavigableMap<Long, Long> getMapLocked(String treeName) {
      return new java.util.TreeMap<>();
   }

   @Override
   public Set<String> getSetLocked(String treeName) {
      return new HashSet<>();
   }

   @Override
   public void onOpenLocked(boolean create) {
   }

   @Override
   public void onAddLocked() {
   }

   @Override
   public void onPutLocked() {
   }

   @Override
   public void onRemoveTreeLocked() {
   }

   @Override
   public void onRemovedLocked() {
   }

   @Override
   public void onCommitLocked() {
   }

   @Override
   public void onCloseLocked() {
      this.onPersist();
   }

   @Override
   public void onPersist() {
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Set contains(String var1, List var2) {
      return super.contains(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void removeTreeSafe(String var1) {
      super.removeTreeSafe(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void removeOldVersionTrees(Configuration.MapDBMapName var1, long var2, long var4) {
      super.removeOldVersionTrees(var1, var2, var4);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isLocked() {
      return super.isLocked();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String getStats() {
      return super.getStats();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean existsLocked(String var1) {
      return super.existsLocked(var1);
   }
}
