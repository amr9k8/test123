package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.ads.fw.logforward.LogForwardHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.util.ThreadUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.MembershipListener;
import org.jgroups.MergeView;
import org.jgroups.View;
import org.jgroups.util.Util;

public class DefaultMembershipListener implements MembershipListener {
   private View lastView = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void viewAccepted(View view) {
      try {
         logger.log(Level.INFO, "Cluster View Changed : {0}", view.toString());
         if (ClusterUtil.isClusteringEnabled()) {
            boolean isPrimary = ClusterUtil.isPrimaryNode();
            if (isPrimary) {
               this.updateIsPrimaryAlive(String.valueOf(System.currentTimeMillis()));
               if (this.lastView == null) {
               }
            } else if (!ClusterUtil.isPrimaryNodeActive() && Util.isCoordinator(view, ClusterManager.getInstance().getAddress())) {
               int size = ClusterUtil.getClusterSize();
               if (!(view.getMembers().size() >= Math.floor(size / 2) + 1.0) && size != 2) {
                  final List<Address> addresses = view.getMembers();
                  ThreadUtil.executeTask(new Runnable() {
                     @Override
                     public void run() {
                        ClusterHandler.markNodesInactive(addresses, "Network partition or primary unavailable");
                     }
                  });
               } else {
                  ThreadUtil.executeTask(new Runnable() {
                     @Override
                     public void run() {
                        ClusterHandler.checkAndUpdateNodeStatus();
                     }
                  });
               }
            }

            ThreadUtil.executeTask(new Runnable() {
               @Override
               public void run() {
                  DefaultMembershipListener.this.reloadMetaData();
                  DefaultMembershipListener.this.resetAppState();

                  try {
                     Messenger.publish("CLUSTER_VIEW_CHANGED", null);
                  } catch (Exception var2) {
                     DefaultMembershipListener.logger.log(Level.INFO, "Exception in publishing topic CLUSTER_VIEW_CHANGED", (Throwable)var2);
                  }
               }
            });
            if (ClusterUtil.isPrimaryNode()) {
               final Address[][] addresses = View.diff(this.lastView, view);
               (new Thread() {
                  @Override
                  public void run() {
                     try {
                        ClusterHandler.checkAndUpdateNodeStatus();
                        if (BalancerHandler.getBalancer().isRunning()) {
                           BalancerHandler.getBalancer().reload();
                        }

                        if (!BalancerHandler.getBalancer().isRunning()) {
                           BalancerHandler.getBalancer().start();
                        }
                     } catch (Exception var4) {
                        DefaultMembershipListener.logger.log(Level.INFO, "", (Throwable)var4);
                     }

                     if (addresses[0].length > 0) {
                        List<String> joinedNodeNames = new ArrayList<>();

                        for (int i = 0; i < addresses[0].length; i++) {
                           joinedNodeNames.add(ClusterManager.getInstance().getName(addresses[0][i]));
                        }

                        if (!ClusterUtil.isFirstRestartAfterSetup()) {
                           try {
                              Messenger.publish("CLUSTER_NEW_NODES_JOINED", joinedNodeNames);
                           } catch (Exception var3) {
                              DefaultMembershipListener.logger.log(Level.INFO, "Exception in publishing topic CLUSTER_NEW_NODES_JOINED", (Throwable)var3);
                           }
                        }
                     }
                  }
               }).start();
            }

            if (view instanceof MergeView) {
               (new Thread() {
                  @Override
                  public void run() {
                     ClusterManager.getInstance().getLockService().unlockAll();
                  }
               }).start();
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in membership listener", (Throwable)var5);
      }

      this.lastView = view;
   }

   private synchronized void resetAppState() {
      try {
         IPRestrictionHandler.resetConfig(0L);
         LogForwardHandler.getInstance().reInitConfig();
         CommonUtil.resetProductCentralizedSettings();
         CommonUtil.resetProductInfos();
         CommonUtil.resetProductParams();
         CommonUtil.isAnyProductIntegrated();
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   private synchronized void reloadMetaData() {
      try {
         Set<String> modules = MetaDataUtil.getAllModuleNames();
         String reloadModules = ClusterUtil.getClusterParam("META_RELOAD_MODULES", "");

         for (String moduleName : modules) {
            if (reloadModules.matches(moduleName)) {
               try {
                  DataDictionary loadedDD = SchemaBrowserUtil.getDataDictionary(moduleName);
                  List tableDefs = loadedDD.getTableDefinitions();

                  for (int i = 0; i < tableDefs.size(); i++) {
                     TableDefinition tableDef = (TableDefinition)tableDefs.get(i);
                     if (MetaDataUtil.getTableDefinitionByName(tableDef.name()) == null) {
                        MetaDataUtil.addTableDefinition(moduleName, tableDef);
                     }
                  }
               } catch (MetaDataException var9) {
                  logger.log(Level.INFO, "Error in reloadMetaData :: {0}", var9.getMessage());
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }
   }

   private void updateIsPrimaryAlive(String isAlive) {
      ClusterUtil.setClusterParam("PRIMARY_ALIVE", isAlive);
   }

   public void suspect(Address address) {
   }

   public void block() {
   }

   public void unblock() {
   }
}
