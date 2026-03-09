package com.manageengine.adssp.server.agent;

import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AgentTaskExecutor {
   private static Logger logger = Logger.getLogger(AgentTaskExecutor.class.getName());
   public static final String OS = "os";
   public static final String WINDOWS_OS = "windows";
   public static final String MAC_OS = "mac os x";
   public static final String LINUX_OS = "linux";
   public static final String[] SUPPORTED_LINUX_DISTROS = new String[]{"ubuntu", "centos", "fedora", "redhat", "red hat distro"};
   public static final String AGENT_VERSION = "version";
   public static final String AGENT_VERSION_NUMBER = "versionNumber";
   public static final String AGENT_CONF_FILE = System.getProperty("server.home") + File.separator + "conf" + File.separator + "AgentPackage.conf";
   public static final String WINDOWS_AGENT_VERSION = "WindowsAgentVersion";
   public static final String MAC_AGENT_VERSION = "MacAgentVersion";
   public static final String LINUX_AGENT_VERSION = "LinuxAgentVersion";
   public static final String NPS_EXTENSION_VERSION = "NpsExtensionVersion";
   public static final String WINDOWS_AGENT_VERSION_KEY = "gina.package.version";
   public static final String MAC_AGENT_VERSION_KEY = "mac.package.version";
   public static final String LINUX_AGENT_VERSION_KEY = "linux.package.version";
   public static final String NPS_EXTENSION_VERSION_KEY = "nps_extension.package.version";
   public static final String TASK_FINSIH_TIME = "installedTime";
   public static final String OS_TYPE = "osType";
   private static HashMap agentsVersionMap = null;

   private static void obtainAgentsVersion() {
      try {
         File agentConfFile = new File(AGENT_CONF_FILE);
         if (agentConfFile.exists()) {
            Properties agentConfProps = new Properties();
            agentConfProps.load(new FileInputStream(agentConfFile));
            agentsVersionMap = new HashMap();
            agentsVersionMap.put("WindowsAgentVersion", agentConfProps.getProperty("gina.package.version"));
            agentsVersionMap.put("MacAgentVersion", agentConfProps.getProperty("mac.package.version"));
            agentsVersionMap.put("LinuxAgentVersion", agentConfProps.getProperty("linux.package.version"));
            agentsVersionMap.put("NpsExtensionVersion", agentConfProps.getProperty("nps_extension.package.version"));
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in AgentTaskExecutor obtainAgentsVersion : ", (Throwable)var2);
      }
   }

   public static void handleRemoteTask(Properties taskProps, String userName, String password, String hostResolutionType) {
      AgentTask remoteAgentTask = null;
      String agentVersion = null;
      String os = taskProps.getProperty("os", "");
      if (isWindows(os)) {
         logger.log(Level.INFO, "AgentTaskExecutor - handleRemoteTask : Windows task");
      } else if (ismacOS(os)) {
         logger.log(Level.INFO, "AgentTaskExecutor - handleRemoteTask : macOS task");
      } else {
         if (!isSupportedLinuxDistro(os)) {
            logger.log(Level.WARNING, "AgentTaskExecutor - handleRemoteTask : Unsupported OS for remote operation");
            taskProps.put("installStatus", "adssp_configuration_gina_mac_error_unsupported_os");
            return;
         }

         remoteAgentTask = new LinuxAgentTask(taskProps, userName, password, hostResolutionType);
         agentVersion = (String)agentsVersionMap.get("LinuxAgentVersion");
      }

      String task = taskProps.getProperty("installAction", "");
      logger.log(Level.INFO, "AgentTaskExecutor - handleRemoteTask - " + task + " operation for a " + os + " machine");

      try {
         String e = task.toLowerCase();
         switch (e) {
            case "install":
               remoteAgentTask.install();
               break;
            case "uninstall":
               remoteAgentTask.uninstall();
               break;
            case "customize":
               remoteAgentTask.customize();
               break;
            case "reinstall":
               remoteAgentTask.reinstall();
               break;
            case "enforce_mfa":
               remoteAgentTask.enforceMFA();
               break;
            default:
               logger.log(Level.WARNING, "AgentTaskExecutor - handleRemoteTask : unknown task");
               throw new Exception("Unknown Remote task");
         }
      } catch (Exception var13) {
         if (!taskProps.containsKey("installStatus")) {
            taskProps.put("installStatus", "adssp_config_gina_mac_err_failed");
         }

         logger.log(Level.WARNING, "AgentTaskExecutor - Error while " + task + " : " + var13.getMessage());
      } finally {
         if (!taskProps.containsKey("installStatus")) {
            logger.log(Level.WARNING, "AgentTaskExecutor - No TASK_STATUS, Setting failure status");
            taskProps.put("installStatus", "adssp_config_gina_mac_err_failed");
         }

         taskProps.put("installedTime", new Long(System.currentTimeMillis()));
         taskProps.put("version", agentVersion);
         taskProps.put("versionNumber", LogonAgentUtils.getAgentVersionNumber(agentVersion));
         taskProps.put("osType", LogonAgentUtils.getOsType("linux"));
      }
   }

   public static boolean isWindows(String os) {
      return !StringUtil.isEmpty(os) ? os.toLowerCase().indexOf("windows") != -1 : false;
   }

   public static boolean ismacOS(String os) {
      return !StringUtil.isEmpty(os) ? os.toLowerCase().indexOf("mac os x") != -1 : false;
   }

   public static boolean isSupportedLinuxDistro(String os) {
      if (!StringUtil.isEmpty(os)) {
         os = os.toLowerCase();

         for (String distro : SUPPORTED_LINUX_DISTROS) {
            if (os.contains(distro)) {
               return true;
            }
         }
      }

      return false;
   }

   public static HashMap getAgentVersion() {
      if (agentsVersionMap == null || agentsVersionMap.isEmpty()) {
         synchronized (AgentTaskExecutor.class) {
            obtainAgentsVersion();
         }
      }

      return agentsVersionMap;
   }

   public static String getAgentVersion(String platform) {
      if (isWindows(platform)) {
         return (String)agentsVersionMap.get("WindowsAgentVersion");
      } else if (ismacOS(platform)) {
         return (String)agentsVersionMap.get("MacAgentVersion");
      } else if (isSupportedLinuxDistro(platform)) {
         return (String)agentsVersionMap.get("LinuxAgentVersion");
      } else {
         return "npsextension".equalsIgnoreCase(platform) ? (String)agentsVersionMap.get("NpsExtensionVersion") : "--";
      }
   }

   static {
      obtainAgentsVersion();
   }
}
