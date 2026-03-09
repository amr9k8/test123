package com.zoho.waf.agent;

import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class WAFAgentPackageNotifier extends WAFAgentServerPostCall {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentPackageNotifier.class.getName());
   private final WAFLocalCacheStore localCacheStore;
   private Collection<DataFormat> agentPackagesToBeCached;
   private JSONArray agentPackagesToBeSend;

   public WAFAgentPackageNotifier(WAFAgentProxy agentProxy, WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      super(agentProxy, "/waf/agent/package");
      this.localCacheStore = localCacheStore;
   }

   private void collectDiscoveredPackages() throws WAFAgentException {
      Collection<DataFormat> storedAgentPackagesData;
      try {
         storedAgentPackagesData = this.localCacheStore.getStoredAgentPackages();
      } catch (GeneralException var9) {
         LOGGER.log(Level.SEVERE, "WAF Agent packages local cache read failed. Exception: {0}", var9.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_PACKAGES_CACHE_READ_FAILED, var9);
      }

      WAFAgentPackageRegistry agentPackageRegistry = this.getAgentProxy().getAgentPackageRegistry();
      if (this.getAgentProxy().isPackageWAFMilestoneDiscoveryEnabled() || this.getAgentProxy().isPackageCACertsDiscoveryEnabled()) {
         this.agentPackagesToBeCached = new ArrayList<>();
         this.agentPackagesToBeSend = new JSONArray();
         if (storedAgentPackagesData != null) {
            for (DataFormat agentPackageData : storedAgentPackagesData) {
               String name = agentPackageData.getString("NAME");
               if (name == null) {
                  LOGGER.log(Level.WARNING, "WAF Agent package with invalid name {0}.", name);
                  throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_PACKAGES_INITIALISATION_FAILED);
               }

               if (this.getAgentProxy().isPackageWAFMilestoneDiscoveryEnabled() && name.equals("WAFMilestone")) {
                  WAFAgentMilestone storedWAFAgentMilestone = new WAFAgentMilestone(agentPackageData);
                  WAFAgentMilestone wafAgentMilestone = this.getAgentProxy().getWAFAgentMilestone();
                  if (!storedWAFAgentMilestone.equals(wafAgentMilestone)) {
                     DataFormat agentMilestoneData = wafAgentMilestone.getData(FormatFactory.JSON);
                     this.agentPackagesToBeSend.put(agentMilestoneData.getOriginal());
                     this.agentPackagesToBeCached.add(agentMilestoneData);
                     continue;
                  }
               }

               if (this.getAgentProxy().isPackageCACertsDiscoveryEnabled() && name.equals("CACerts")) {
                  WAFAgentCACerts storedAgentCACerts = new WAFAgentCACerts(agentPackageData);
                  WAFAgentCACerts agentCACerts = (WAFAgentCACerts)agentPackageRegistry.getPackage("CACerts");
                  if (!storedAgentCACerts.equals(agentCACerts)) {
                     DataFormat caCertsData = agentCACerts.getData(FormatFactory.JSON);
                     this.agentPackagesToBeSend.put(caCertsData.getOriginal());
                     this.agentPackagesToBeCached.add(caCertsData);
                     continue;
                  }
               }

               this.agentPackagesToBeCached.add(agentPackageData);
            }
         } else {
            LOGGER.log(Level.WARNING, "WAF Agent packages details not found in local store. Agent Id: {0}", this.getAgentProxy().getWAFAgent().getAgentId());
            if (this.getAgentProxy().isPackageWAFMilestoneDiscoveryEnabled()) {
               WAFPackage wafMilestone = this.getAgentProxy().getWAFAgentMilestone();
               DataFormat agentMilestoneData = wafMilestone.getData(FormatFactory.JSON);
               this.agentPackagesToBeSend.put(agentMilestoneData.getOriginal());
               this.agentPackagesToBeCached.add(wafMilestone.getData(FormatFactory.JSON));
            }

            if (this.getAgentProxy().isPackageCACertsDiscoveryEnabled()) {
               WAFPackage agentCACerts = agentPackageRegistry.getPackage("CACerts");
               DataFormat caCertsData = agentCACerts.getData(FormatFactory.JSON);
               this.agentPackagesToBeSend.put(caCertsData.getOriginal());
               this.agentPackagesToBeCached.add(caCertsData);
            }
         }
      }
   }

   private void initBodyParams() {
      this.addPortalIDToBodyParam();
      this.addAppIdToBodyParam();
      this.addBodyParam("agentId", this.getAgentProxy().getWAFAgent().getAgentId());
      this.addBodyParam("agentPackage", this.agentPackagesToBeSend.toString());
   }

   public void send() throws WAFAgentServerCallException, WAFAgentException {
      this.collectDiscoveredPackages();
      if (this.agentPackagesToBeSend != null && !this.agentPackagesToBeSend.isEmpty()) {
         this.initBodyParams();
         this.doCall();
         LOGGER.log(Level.INFO, "Changed agent packages details has been notified to WAF Server");
         this.localCacheStore.storeAgentPackagesLocalCache(this.agentPackagesToBeCached);
      }
   }
}
