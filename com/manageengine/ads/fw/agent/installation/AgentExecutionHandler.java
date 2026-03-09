package com.manageengine.ads.fw.agent.installation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AgentExecutionHandler {
   private static int threadPoolSize = 10;
   private static ArrayList<AgentWorkerThread> threads = new ArrayList<>();
   private static int executorSetLimit = 10;
   private static List<ExecutorSet> setOfExecutors = Collections.synchronizedList(new ArrayList<>());
   private static LinkedHashMap<Integer, ExecutorSet> hashSetOfExecutors = new LinkedHashMap<>();
   private static int lastSetIndex = -1;

   public static boolean setExecutorLimit(int limit) {
      if (setOfExecutors.size() == 0) {
         return false;
      } else {
         executorSetLimit = limit;
         return true;
      }
   }

   private static int getNextGenerationID() {
      if (hashSetOfExecutors.size() > 0) {
         int prev = -1;

         for (Entry<Integer, ExecutorSet> entry : hashSetOfExecutors.entrySet()) {
            Integer val = entry.getKey();
            if (prev == -1) {
               if (val > 1) {
                  return 1;
               }

               prev = val;
            } else {
               if (val - prev > 1) {
                  return prev + 1;
               }

               prev = val;
            }
         }

         return prev + 1;
      } else {
         return 1;
      }
   }

   public static int installAgent(ArrayList workstations, String agentName) {
      return installAgent(workstations, agentName, true, null, null, null, false);
   }

   public static int installAgent(ArrayList workstations, String agentName, boolean isParallel, boolean restartNeeded) {
      return installAgent(workstations, agentName, isParallel, null, null, null, restartNeeded);
   }

   public static int installAgent(ArrayList workstations, String agentName, boolean isParallel, HashMap additionalParameters, boolean restartNeeded) {
      return installAgent(workstations, agentName, isParallel, null, null, null, restartNeeded);
   }

   public static int installAgent(
      ArrayList workstations,
      String agentName,
      boolean isParallel,
      RemoteCommand preActions,
      RemoteCommand postActions,
      HashMap additionalParameters,
      boolean restartNeeded
   ) {
      return submitTask(workstations, agentName, "install", isParallel, preActions, postActions, additionalParameters, restartNeeded);
   }

   public static int uninstallAgent(ArrayList workstations, String agentName) {
      return uninstallAgent(workstations, agentName, true, null, null, null, false);
   }

   public static int uninstallAgent(ArrayList workstations, String agentName, boolean isParallel, boolean restartNeeded) {
      return uninstallAgent(workstations, agentName, isParallel, null, null, null, restartNeeded);
   }

   public static int uninstallAgent(
      ArrayList workstations,
      String agentName,
      boolean isParallel,
      RemoteCommand preActions,
      RemoteCommand postActions,
      HashMap additionalParameters,
      boolean restartNeeded
   ) {
      return submitTask(workstations, agentName, "uninstall", isParallel, preActions, postActions, additionalParameters, restartNeeded);
   }

   public static int upgradeAgent(ArrayList workstations, String agentName) {
      return upgradeAgent(workstations, agentName, true, null, null, null, false);
   }

   public static int upgradeAgent(ArrayList workstations, String agentName, boolean isParallel, boolean restartNeeded) {
      return upgradeAgent(workstations, agentName, isParallel, null, null, null, restartNeeded);
   }

   public static int upgradeAgent(
      ArrayList workstations,
      String agentName,
      boolean isParallel,
      RemoteCommand preActions,
      RemoteCommand postActions,
      HashMap additionalParameters,
      boolean restartNeeded
   ) {
      return submitTask(workstations, agentName, "upgrade", isParallel, preActions, postActions, additionalParameters, restartNeeded);
   }

   private static synchronized int submitTask(
      ArrayList workstations,
      String agentName,
      String executeAction,
      boolean isParallel,
      RemoteCommand preActions,
      RemoteCommand postActions,
      HashMap additionalParameters,
      boolean restartNeeded
   ) {
      synchronized (setOfExecutors) {
         if (setOfExecutors.size() >= executorSetLimit) {
            return -1;
         } else {
            int genID;
            synchronized (hashSetOfExecutors) {
               genID = getNextGenerationID();
               ExecutorSet executorSet = new ExecutorSet(workstations, agentName, executeAction, genID);
               executorSet.setParallelExecution(isParallel);
               executorSet.setPreActions(preActions);
               executorSet.setPostActions(postActions);
               executorSet.setIsRestartNeeded(restartNeeded);
               executorSet.setAdditionalParameters(additionalParameters);
               setOfExecutors.add(executorSet);
               hashSetOfExecutors.put(genID, executorSet);
            }

            return genID;
         }
      }
   }

   static AgentTask getNextTask() {
      synchronized (setOfExecutors) {
         if (setOfExecutors.size() == 0) {
            return null;
         } else {
            int currentIndex = lastSetIndex + 1;
            if (currentIndex > setOfExecutors.size() - 1) {
               currentIndex = 0;
            }

            lastSetIndex = currentIndex;
            ExecutorSet set = setOfExecutors.get(currentIndex);
            if (!set.isTaskAvailable()) {
               setOfExecutors.remove(currentIndex);
               if (lastSetIndex >= currentIndex) {
                  lastSetIndex--;
               }

               return null;
            } else {
               return set.getNextTask();
            }
         }
      }
   }

   static synchronized boolean updateExecutionStatus(int generationID, String workstationGUID, Hashtable executionStatus) {
      boolean isParallelExecution = false;
      synchronized (hashSetOfExecutors) {
         hashSetOfExecutors.get(generationID).updateExecutionStatus(workstationGUID, executionStatus);
         isParallelExecution = hashSetOfExecutors.get(generationID).isParallel();
      }

      if (executionStatus != null && executionStatus.get("EXECUTION_STATUS") != null) {
         int i = 0;
         if (((Integer)executionStatus.get("EXECUTION_STATUS") == 10 || (Integer)executionStatus.get("EXECUTION_STATUS") == 12) && !isParallelExecution) {
            synchronized (setOfExecutors) {
               for (int var12 = 0; var12 < setOfExecutors.size(); var12++) {
                  ExecutorSet set = setOfExecutors.get(var12);
                  if (set.getGenerationID() == generationID) {
                     setOfExecutors.remove(var12);
                     if (lastSetIndex >= var12) {
                        lastSetIndex--;
                     }
                  }
               }
            }
         }
      }

      return true;
   }

   public static boolean closeReference(Integer generationID) {
      synchronized (hashSetOfExecutors) {
         hashSetOfExecutors.remove(generationID);
         return true;
      }
   }

   public static boolean stopExecution(Integer generationID) {
      boolean flag = false;
      synchronized (setOfExecutors) {
         for (int i = 0; i < setOfExecutors.size(); i++) {
            ExecutorSet set = setOfExecutors.get(i);
            if (set.getGenerationID() == generationID) {
               setOfExecutors.remove(i);
               if (lastSetIndex >= i) {
                  lastSetIndex--;
               }

               flag = true;
            }
         }

         return flag;
      }
   }

   public static Map getExecutionStatus(int generationID) {
      Map stat = null;
      synchronized (hashSetOfExecutors) {
         return hashSetOfExecutors.get(generationID).getExecutionStatus();
      }
   }

   public static Map getDetailedExecutionStatus(int generationID) {
      Map detailedStat = null;
      synchronized (hashSetOfExecutors) {
         return hashSetOfExecutors.get(generationID).getDetailedExecutionStatus();
      }
   }

   public static JSONArray getStatus(int generationId) {
      JSONArray resultantArray = new JSONArray();
      Map<String, Object> executionStatus = getExecutionStatus(generationId);

      for (String key : executionStatus.keySet()) {
         try {
            JSONObject machineStatus = new JSONObject();
            String actionName = hashSetOfExecutors.get(generationId).getActionName();
            JSONArray statusArray = new JSONArray();
            Integer exeStatus = (Integer)executionStatus.get(key);
            if (exeStatus == 0) {
               if (actionName.equalsIgnoreCase("install")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.installation_not_started"));
               } else if (actionName.equalsIgnoreCase("uninstall")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.uninstallation_not_started"));
               } else if (actionName.equalsIgnoreCase("upgrade")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.upgradation_not_started"));
               }
            } else if (exeStatus == 1) {
               if (actionName.equalsIgnoreCase("install")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.installation_running"));
               } else if (actionName.equalsIgnoreCase("uninstall")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.uninstallation_running"));
               } else if (actionName.equalsIgnoreCase("upgrade")) {
                  statusArray.put(new JSONObject().put("status", "ads.agent.upgradation_running"));
               }
            } else if (exeStatus == 2) {
               Hashtable<String, Object> detailedStatus = (Hashtable<String, Object>)getDetailedExecutionStatus(generationId);
               Hashtable resultantStatus = (Hashtable)detailedStatus.get(key);
               statusArray = getDetailedStatus(resultantStatus, actionName);
            }

            machineStatus.put("machineName", key);
            machineStatus.put("status", statusArray);
            resultantArray.put(machineStatus);
         } catch (JSONException var12) {
            var12.printStackTrace();
         }
      }

      return resultantArray;
   }

   private static JSONArray getDetailedStatus(Hashtable resultantStatus, String actionName) {
      JSONArray statusArray = new JSONArray();
      Integer executionStatus = (Integer)resultantStatus.get("EXECUTION_STATUS");

      try {
         if (executionStatus == 5) {
            Integer tempStat = (Integer)resultantStatus.get("INSTALLATION_STATUS");
            statusArray.put(new JSONObject().put("status", "ads.agent.install_failed"));
            String statusStr = getStatusStr(tempStat);
            statusArray.put(new JSONObject().put("status", statusStr));
         } else if (executionStatus == 4) {
            statusArray.put(new JSONObject().put("status", "ads.agent.install_success"));
         } else if (executionStatus == 7) {
            Integer tempStat = (Integer)resultantStatus.get("UNINSTALLATION_STATUS");
            statusArray.put(new JSONObject().put("status", "ads.agent.uninstall_failed"));
            String statusStr = getStatusStr(tempStat);
            statusArray.put(new JSONObject().put("status", statusStr));
         } else if (executionStatus == 6) {
            statusArray.put(new JSONObject().put("status", "ads.agent.uninstall_success"));
         } else if (executionStatus == 12) {
            if (actionName.equalsIgnoreCase("install")) {
               statusArray.put(new JSONObject().put("status", "ads.agent.install_success"));
            } else if (actionName.equalsIgnoreCase("uninstall")) {
               statusArray.put(new JSONObject().put("status", "ads.agent.uninstall_success"));
            }

            statusArray.put(new JSONObject().put("status", "ads.agent.but_machine_doesnt_up_after_restart"));
         }

         Integer restartStatus = (Integer)resultantStatus.get("RESTART_STATUS");
         if (restartStatus != null) {
            if (restartStatus == 10) {
               statusArray.put(new JSONObject().put("status", "ads.agent.but_restart_operation_failed"));
            } else if (restartStatus == 11) {
               statusArray.put(new JSONObject().put("status", "ads.agent.but_restart_down_failed"));
            }
         }
      } catch (JSONException var6) {
         var6.printStackTrace();
      }

      return statusArray;
   }

   private static String getStatusStr(Integer statusInt) {
      if (statusInt == 17) {
         return "ads.agent.network_not_accessible_or_invalid_credentials";
      } else if (statusInt == 18) {
         return "ads.agent.agent_already_installed";
      } else if (statusInt == 20) {
         return "ads.agent.agent_not_installed_before";
      } else if (statusInt == 21) {
         return "ads.agent.execution_time_exceeded";
      } else if (statusInt == 19) {
         return "ads.agent.some_error_occured";
      } else if (statusInt == 5) {
         return "ads.agent.install_failed";
      } else if (statusInt == 4) {
         return "ads.agent.install_success";
      } else if (statusInt == 7) {
         return "ads.agent.uninstall_failed";
      } else if (statusInt == 6) {
         return "ads.agent.uninstall_success";
      } else if (statusInt == 8) {
         return "ads.agent.upgrade_success";
      } else if (statusInt == 9) {
         return "ads.agent.upgrade_failed";
      } else if (statusInt == 1) {
         return "ads.agent.preaction_failed";
      } else if (statusInt == 3) {
         return "ads.agent.postaction_failed";
      } else if (statusInt == 10 || statusInt == 11 || statusInt == 12) {
         return "ads.agent.restart_failed";
      } else if (statusInt == 13) {
         return "ads.agent.restart_success";
      } else if (statusInt == 14) {
         return "ads.agent.execution_cancelled";
      } else if (statusInt == 22) {
         return "ads.agent.error_success_reboot_required";
      } else if (statusInt == 23) {
         return "ads.agent.error_invalid_data";
      } else if (statusInt == 24) {
         return "ads.agent.error_invalid_parameter";
      } else if (statusInt == 25) {
         return "ads.agent.error_install_service_failure";
      } else if (statusInt == 26) {
         return "ads.agent.error_install_userexit";
      } else if (statusInt == 27) {
         return "ads.agent.error_install_failure";
      } else if (statusInt == 28) {
         return "ads.agent.error_install_suspend";
      } else if (statusInt == 29) {
         return "ads.agent.error_unknown_feature";
      } else if (statusInt == 30) {
         return "ads.agent.error_unknown_component";
      } else if (statusInt == 31) {
         return "ads.agent.error_unknown_property";
      } else if (statusInt == 32) {
         return "ads.agent.error_invalid_handle_state";
      } else if (statusInt == 33) {
         return "ads.agent.error_bad_configuration";
      } else if (statusInt == 34) {
         return "ads.agent.error_index_absent";
      } else if (statusInt == 35) {
         return "ads.agent.error_install_source_absent";
      } else if (statusInt == 36) {
         return "ads.agent.error_install_package_version";
      } else if (statusInt == 37) {
         return "ads.agent.error_product_uninstalled";
      } else if (statusInt == 38) {
         return "ads.agent.error_bad_query_syntax";
      } else if (statusInt == 39) {
         return "ads.agent.error_invalid_field";
      } else if (statusInt == 40) {
         return "ads.agent.error_install_already_running";
      } else if (statusInt == 41) {
         return "ads.agent.error_install_package_open_failed";
      } else if (statusInt == 42) {
         return "ads.agent.error_install_package_invalid";
      } else if (statusInt == 43) {
         return "ads.agent.error_install_ui_failure";
      } else if (statusInt == 44) {
         return "ads.agent.error_install_log_failure";
      } else if (statusInt == 45) {
         return "ads.agent.error_install_language_unsupported";
      } else if (statusInt == 46) {
         return "ads.agent.error_install_transform_failure";
      } else if (statusInt == 47) {
         return "ads.agent.error_install_package_rejected";
      } else if (statusInt == 48) {
         return "ads.agent.error_function_not_called";
      } else if (statusInt == 49) {
         return "ads.agent.error_function_failed";
      } else if (statusInt == 50) {
         return "ads.agent.error_invalid_table";
      } else if (statusInt == 51) {
         return "ads.agent.error_datatype_mismatch";
      } else if (statusInt == 52) {
         return "ads.agent.error_unsupported_type";
      } else if (statusInt == 53) {
         return "ads.agent.error_create_failed";
      } else if (statusInt == 54) {
         return "ads.agent.error_install_temp_unwritable";
      } else if (statusInt == 55) {
         return "ads.agent.error_install_platform_unsupported";
      } else if (statusInt == 56) {
         return "ads.agent.error_install_notused";
      } else if (statusInt == 57) {
         return "ads.agent.error_patch_package_open_failed";
      } else if (statusInt == 58) {
         return "ads.agent.error_patch_package_invalid";
      } else if (statusInt == 59) {
         return "ads.agent.error_patch_package_unsupported";
      } else if (statusInt == 60) {
         return "ads.agent.error_invalid_command_line";
      } else if (statusInt == 61) {
         return "ads.agent.error_install_remote_disallowed";
      } else if (statusInt == 62) {
         return "ads.agent.error_success_reboot_initiated";
      } else {
         return statusInt == 63 ? "ads.agent.error_patch_target_not_found" : "";
      }
   }

   static {
      for (int i = 0; i < threadPoolSize; i++) {
         threads.add(new AgentWorkerThread());
      }

      for (AgentWorkerThread thread : threads) {
         thread.start();
      }
   }
}
