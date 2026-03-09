package com.manageengine.adssp.client.agent;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.ZipUtility;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipOutputStream;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class LogonAgentConfigurationServlet {
   private static Logger logger = Logger.getLogger(LogonAgentConfigurationServlet.class.getName());
   private static volatile LogonAgentConfigurationServlet instance = null;
   private static final int BUFFER_SIZE = 4096;
   public static final String MAC_AGENT = "ADSelfServicePlusMacLoginAgent.pkg";
   public static final String LINUX_AGENT_32BIT_FILE = "ADSSPLinuxClient.tar.gz";
   public static final String LINUX_AGENT_64BIT_FILE = "ADSSPLinuxClient64.tar.gz";
   public static final String LINUX_AGENT_INSTALLATION_SCRIPT = "installLinuxAgent.sh";

   public static LogonAgentConfigurationServlet getInstance() {
      if (instance == null) {
         synchronized (LogonAgentConfigurationServlet.class) {
            if (instance == null) {
               instance = new LogonAgentConfigurationServlet();
            }
         }
      }

      return instance;
   }

   public void getEncryptedInstallationKeys(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObject = new JSONObject();
         JSONObject installationKeys = LogonAgentUtils.getInstallationKeys(true);
         responseObject.put("WINDOWS_INSTALLATION_KEY", LogonAgentUtils.encryptKey(installationKeys.optString("WINDOWS_INSTALLATION_KEY")));
         responseObject.put("MAC_INSTALLATION_KEY", LogonAgentUtils.encryptKey(installationKeys.optString("MAC_INSTALLATION_KEY")));
         responseObject.put("LINUX_INSTALLATION_KEY", LogonAgentUtils.encryptKey(installationKeys.optString("LINUX_INSTALLATION_KEY")));
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: getEncryptedInstallationKeys : Exception - ", var5.getMessage());
      }
   }

   public void regenerateInstallationKey(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         String osType = request.getParameter("OS");
         responseObject.put("INSTALLATION_KEY", osType != null ? LogonAgentUtils.encryptKey(LogonAgentUtils.regenerateInstallationKey(osType)) : "");
         responseObject.put("sSTATUS", "adssp.configuration.admin_tools.logonagent.installation_key.generate_success");
      } catch (Exception var5) {
         responseObject.put("eSTATUS", "adssp.configuration.admin_tools.logonagent.installation_key.generate_failed");
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: getEncryptedInstallationKeys : Exception - ", var5.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static void downloadAgentSoftware(HttpServletRequest request, HttpServletResponse response) throws Exception {
      FileInputStream inputStream = null;
      OutputStream outStream = null;
      ZipOutputStream zipOut = null;
      ByteArrayOutputStream baos = null;

      try {
         try {
            logger.log(Level.INFO, "LogonAgentConfigurationServlet :: downloadAgentSoftware : Download function start");
            String fileName = "";
            response.setContentType("application/octet-stream");
            if ("Windows".equalsIgnoreCase(request.getParameter("PLATFORM"))) {
               fileName = "ADSelfServicePlusClientSoftware.msi";
            } else if ("macOS".equalsIgnoreCase(request.getParameter("PLATFORM"))) {
               fileName = "ADSelfServicePlusMacLoginAgent.pkg";
            } else if ("Linux".equalsIgnoreCase(request.getParameter("PLATFORM"))) {
               File agent32Bit = new File(LogonAgentUtils.BIN_LOCATION + File.separator + "ADSSPLinuxClient.tar.gz");
               File agent64Bit = new File(LogonAgentUtils.BIN_LOCATION + File.separator + "ADSSPLinuxClient64.tar.gz");
               File agentInstallScript = new File(LogonAgentUtils.BIN_LOCATION + File.separator + "installLinuxAgent.sh");
               baos = new ByteArrayOutputStream();
               zipOut = new ZipOutputStream(baos);
               ZipUtility.compressFiles("LinuxAgentSoftware", zipOut, new File[]{agent32Bit, agent64Bit, agentInstallScript});
               zipOut.close();
               byte[] zipBytes = baos.toByteArray();
               response.setHeader("Content-Disposition", "attachment; filename=\"LinuxAgentSoftware.zip\"");
               response.setContentLength(zipBytes.length);
               response.getOutputStream().write(zipBytes);
               response.flushBuffer();
               logger.log(Level.INFO, "LogonAgentConfigurationServlet :: downloadAgentSoftware : Download function ends...");
               return;
            }

            String filePath = LogonAgentUtils.BIN_LOCATION + File.separator + fileName;
            File logonAgentFile = new File(filePath);
            inputStream = new FileInputStream(logonAgentFile);
            response.setContentLength((int)logonAgentFile.length());
            response.setHeader("Content-Disposition", "attachment; filename=\"" + logonAgentFile.getName() + "\"");
            outStream = response.getOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead = -1;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
               outStream.write(buffer, 0, bytesRead);
               outStream.flush();
            }

            response.flushBuffer();
            logger.log(Level.INFO, "LogonAgentConfigurationServlet :: downloadAgentSoftware : Download function ends...");
         } catch (Exception var14) {
            logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: downloadAgentSoftware : Exception - ", var14.getMessage());
         }
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(new Object[]{inputStream, outStream, zipOut, baos});
      }
   }

   public static void getWindowsMSIInstallCommand(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObject = new JSONObject();
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         customProps.put(
            "INSTALLATION_KEY",
            CommonUtil.isDemo() ? "abcdefghijklmn**********opqrstuvwxyz" : LogonAgentUtils.encryptKey(LogonAgentUtils.getInstallationKey("WINDOWS", true))
         );
         HashMap<String, String> gpoProps = new LinkedHashMap<>();
         boolean isWorkgroup = !StringUtil.isEmpty(request.getParameter("IS_WORKGROUP_MACHINE"))
            && Boolean.parseBoolean(request.getParameter("IS_WORKGROUP_MACHINE"));
         boolean hasWorkgroupPermission = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"));
         if (!hasWorkgroupPermission && isWorkgroup) {
            logger.log(Level.SEVERE, "User don't have permission for workgroup");
         }

         String[] customPropList = hasWorkgroupPermission && isWorkgroup
            ? LogonAgentUtils.WORKGROUP_AGENT_CUSTOM_PROPS
            : LogonAgentUtils.WINDOWS_AGENT_CUSTOM_PROPS;
         String[] agentInstallParams = hasWorkgroupPermission && isWorkgroup
            ? LogonAgentUtils.WORKGROUP_AGENT_INSTALL_PARAMS
            : LogonAgentUtils.WINDOWS_AGENT_INSTALL_PARAMS;

         for (int i = 0; i < customPropList.length; i++) {
            if (customProps.get(customPropList[i]) != null) {
               String customPropValue = customProps.remove(customPropList[i]).toString();
               if (customPropValue != null && !customPropValue.equalsIgnoreCase("")) {
                  gpoProps.put(agentInstallParams[i], customPropValue);
               }
            }
         }

         StringBuilder sccmCommand = new StringBuilder().append("msiexec /i \"ADSelfServicePlusClientSoftware.msi\"");

         for (Entry<String, String> entry : gpoProps.entrySet()) {
            sccmCommand.append(" " + entry.getKey() + "=\"" + entry.getValue().replaceAll("\"", "\"\"") + "\"");
         }

         sccmCommand.append(" /qb");
         responseObject.put("GINA_SCCM_COMMAND", sccmCommand.toString());
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: getWindowsMSIInstallCommand : Exception - ", var12.getMessage());
      }
   }

   public static void getMacShellInstallCommand(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObject = new JSONObject();
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         StringBuilder cmd = new StringBuilder().append("sudo -S -u root sh ").append("installMacAgent.sh -install -pkg ADSelfServicePlusMacLoginAgent.pkg ");
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         customProps.put(
            "INSTALLATION_KEY",
            CommonUtil.isDemo() ? "abcdefghijklmn**********opqrstuvwxyz" : LogonAgentUtils.encryptKey(LogonAgentUtils.getInstallationKey("MAC", true))
         );

         for (int i = 0; i < LogonAgentUtils.MAC_AGENT_CUSTOM_PROPS.length; i++) {
            String param = customProps.get(LogonAgentUtils.MAC_AGENT_CUSTOM_PROPS[i]) != null
               ? StrUtil.sshEscape(String.valueOf(customProps.get(LogonAgentUtils.MAC_AGENT_CUSTOM_PROPS[i])))
               : null;
            if (param != null && !param.equals("")) {
               cmd.append(" -" + LogonAgentUtils.MAC_AGENT_INSTALL_PARAMS[i] + " \"").append(rb.getString(param) + "\"");
            }
         }

         responseObject.put("MAC_INSTALL_CMD", cmd.toString());
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: getMacShellInstallCommand : Exception - ", var8.getMessage());
      }
   }

   public static void getLinuxShellInstallCommand(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObject = new JSONObject();
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         customProps.put(
            "INSTALLATION_KEY",
            CommonUtil.isDemo() ? "abcdefghijklmn**********opqrstuvwxyz" : LogonAgentUtils.encryptKey(LogonAgentUtils.getInstallationKey("LINUX", true))
         );
         StringBuilder scriptParamsCmd = new StringBuilder();
         scriptParamsCmd.append("sudo bash installLinuxAgent.sh -install ");

         for (int i = 0; i < LogonAgentUtils.LINUX_AGENT_INSTALL_PARAMS.length; i++) {
            String paramValue = null;
            if (customProps.containsKey(LogonAgentUtils.LINUX_AGENT_CUSTOM_PROPS[i])) {
               paramValue = String.valueOf(customProps.get(LogonAgentUtils.LINUX_AGENT_CUSTOM_PROPS[i]));
               if (paramValue.startsWith("adssp.")) {
                  paramValue = rb.getString(paramValue);
               }
            }

            if (!StringUtil.isEmpty(paramValue)) {
               scriptParamsCmd.append("-" + LogonAgentUtils.LINUX_AGENT_INSTALL_PARAMS[i] + " '")
                  .append(StringUtil.escapeSingleQuotedShellString(paramValue) + "'");
            }

            scriptParamsCmd.append(" ");
         }

         String defaultDomainInMachine = ADSSPPersUtil.getSyMParameter("SYSTEM_DEFAULT_DOMAIN");
         String installCmd = scriptParamsCmd.toString();
         if (!StringUtil.isEmpty(defaultDomainInMachine)) {
            installCmd = String.format("%s -%s '%s'", installCmd, "defaultDomain", defaultDomainInMachine);
         }

         responseObject.put("LINUX_INSTALL_CMD", installCmd);
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: getLinuxShellInstallCommand : Exception - ", var8.getMessage());
      }
   }

   public void downloadWindowsVBScript(HttpServletRequest request, HttpServletResponse response) throws Exception {
      FileInputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);
      BufferedReader reader = null;
      BufferedWriter buffWriter = null;

      try {
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         customProps.put("INSTALLATION_KEY", LogonAgentUtils.encryptKey(LogonAgentUtils.getInstallationKey("WINDOWS", true)));
         boolean isWorkgroup = !StringUtil.isEmpty(request.getParameter("IS_WORKGROUP_MACHINE"))
            && Boolean.parseBoolean(request.getParameter("IS_WORKGROUP_MACHINE"));
         boolean hasWorkgroupPermission = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"));
         if (!hasWorkgroupPermission && isWorkgroup) {
            logger.log(Level.SEVERE, "User don't have permission for workgroup");
         }

         String[] customPropList = hasWorkgroupPermission && isWorkgroup
            ? LogonAgentUtils.WORKGROUP_AGENT_CUSTOM_PROPS
            : LogonAgentUtils.WINDOWS_AGENT_CUSTOM_PROPS;
         String[] agentInstallParams = hasWorkgroupPermission && isWorkgroup
            ? LogonAgentUtils.WORKGROUP_AGENT_INSTALL_PARAMS
            : LogonAgentUtils.WINDOWS_AGENT_INSTALL_PARAMS;
         HashMap<String, String> gpoProps = new LinkedHashMap<>();

         for (int i = 0; i < customPropList.length; i++) {
            if (customProps.get(customPropList[i]) != null) {
               String customPropValue = customProps.remove(customPropList[i]).toString();
               if (customPropValue != null) {
                  gpoProps.put("%" + agentInstallParams[i] + "%", StringUtil.vbStringEscape(customPropValue));
               }
            } else {
               gpoProps.put("%" + agentInstallParams[i] + "%", "");
            }
         }

         if (isWorkgroup) {
            for (String workgroupExcludeParam : LogonAgentUtils.WORKGROUP_EXCLUDE_PARAMS) {
               gpoProps.put("%" + workgroupExcludeParam + "%", "");
            }
         }

         File tempDir = new File(FileUtil.WEBAPP_HOME + File.separator + "temp");
         if (!tempDir.exists()) {
            tempDir.mkdirs();
         }

         File tempGinaDir = new File(tempDir.getAbsolutePath() + File.separator + "ginaScript");
         if (tempGinaDir.exists()) {
            tempGinaDir.delete();
         }

         tempGinaDir.mkdirs();
         File ginaSetupScript = new File(LogonAgentUtils.BIN_LOCATION + File.separator + "ReinstallAgent.vbs");
         File ginaTempSetupScript = new File(tempGinaDir.getAbsolutePath() + File.separator + "ReinstallAgent.vbs");
         FileUtils.copyFile(ginaSetupScript, ginaTempSetupScript);
         ResourceBundleMgr rb = ResourceBundleMgr.getInstance();
         Long localeId = rb.getUserLocaleId(AuthUtil.getUserCredential().getLoginId());
         Charset encoding = StandardCharsets.UTF_16LE;
         if (localeId.equals(rb.getLocaleId("zh_CN"))) {
            encoding = Charset.forName("GB2312");
         } else if (localeId.equals(rb.getLocaleId("zh_TW"))) {
            encoding = Charset.forName("Big5");
         }

         reader = new BufferedReader(new InputStreamReader(new FileInputStream(ginaTempSetupScript), StandardCharsets.UTF_16LE));
         String line = reader.readLine();

         StringBuilder scriptConterBuilder;
         for (scriptConterBuilder = new StringBuilder(""); line != null; line = reader.readLine()) {
            scriptConterBuilder.append(line);
            scriptConterBuilder.append(System.lineSeparator());
         }

         reader.close();
         String scriptContent = scriptConterBuilder.toString();
         if (scriptContent.startsWith("\ufeff")) {
            scriptContent = scriptContent.substring(1);
         }

         for (Entry<String, String> prop : gpoProps.entrySet()) {
            String key = prop.getKey();
            String value = prop.getValue();
            scriptContent = scriptContent.replaceAll(key, value);
         }

         OutputStreamWriter osWriter = new OutputStreamWriter(new FileOutputStream(ginaTempSetupScript), encoding);
         buffWriter = new BufferedWriter(osWriter);
         buffWriter.write(scriptContent);
         buffWriter.flush();
         buffWriter.close();
         response.setContentType("application/octet-stream");
         response.setContentLength((int)ginaTempSetupScript.length());
         response.setHeader("Content-Disposition", "attachment;filename=\"ReinstallAgent.vbs\"");
         in = new FileInputStream(ginaTempSetupScript);
         byte[] sendData = new byte[(int)ginaTempSetupScript.length()];
         in.read(sendData);
         bos.write(sendData, 0, sendData.length);
         bos.flush();
         response.flushBuffer();
      } catch (Exception var31) {
         logger.log(Level.SEVERE, "LogonAgentConfigurationServlet :: downloadWindowsVBScript : Exception - ", var31.getMessage());
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(new Object[]{reader, buffWriter, outStream, bos, in});
      }
   }
}
