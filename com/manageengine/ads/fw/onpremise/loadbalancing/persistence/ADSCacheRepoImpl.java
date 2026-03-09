package com.manageengine.ads.fw.onpremise.loadbalancing.persistence;

import com.adventnet.persistence.cache.CacheRepositoryImpl;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import java.util.List;

public class ADSCacheRepoImpl extends CacheRepositoryImpl {
   public ADSCacheRepoImpl() {
      ClusterHandler.registerPersistenceCacheRepo(this);
   }

   public void clearCachedData() {
      super.clearCachedData();
      if (ClusterUtil.isClusteringEnabledAndActive()) {
         ClusterUtil.clearCacheOnOtherNodes(null);
      }
   }

   public void clearCachedDataWOCLuster() {
      super.clearCachedData();
   }

   public void clearCachedData(String dbID) {
      super.clearCachedData(dbID);
      if (ClusterUtil.isClusteringEnabledAndActive()) {
         ClusterUtil.clearCacheOnOtherNodes(dbID);
      }
   }

   public void clearCachedDataWOCluster(String dbID) {
      super.clearCachedData(dbID);
   }

   public void removeCachedData(Object refId) {
      super.removeCachedData(refId);
      if (ClusterUtil.isClusteringEnabledAndActive()) {
         ClusterUtil.removeCacheOnOtherNodes(refId);
      }
   }

   public List removeCachedData(List tablesList) {
      List list = super.removeCachedData(tablesList);
      if (ClusterUtil.isClusteringEnabledAndActive()) {
         ClusterUtil.removeCacheOnOtherNodes(tablesList);
      }

      return list;
   }

   public List removeCacheDataWOCluster(List tablesList) {
      return super.removeCachedData(tablesList);
   }

   public void removeCacheDataWOCluster(Object refId) {
      super.removeCachedData(refId);
   }
}
