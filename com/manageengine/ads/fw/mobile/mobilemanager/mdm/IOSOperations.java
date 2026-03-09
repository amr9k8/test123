package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.adventnet.iam.security.SecurityUtil;
import com.dd.plist.NSArray;
import com.dd.plist.NSData;
import com.dd.plist.NSDictionary;
import com.dd.plist.XMLPropertyListParser;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.DeviceEnrollHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class IOSOperations extends HttpServlet {
   private static Logger out = Logger.getLogger(IOSOperations.class.getName());
   private static final long serialVersionUID = 1L;

   public static void performAction(String installationID, HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String xmlData = parseRequest(request);
         Boolean performTask = false;
         JSONObject command = new JSONObject();
         InputStream inputStream = new ByteArrayInputStream(xmlData.getBytes());
         if (!inputStream.markSupported()) {
            inputStream = new BufferedInputStream(inputStream);
         }

         DocumentBuilder builder = SecurityUtil.getDocumentBuilder();
         builder.setEntityResolver(new IOSOperations.PlistDtdResolver());
         NSDictionary mainDict = (NSDictionary)XMLPropertyListParser.parse(builder.parse(inputStream));
         if (mainDict.objectForKey("MessageType") != null) {
            if (mainDict.objectForKey("MessageType").toString().equals("Authenticate")) {
               response.setStatus(200);
            } else if (mainDict.objectForKey("MessageType").toString().equals("CheckOut")) {
               DeviceHandler.removeDeviceFromDB(command, installationID);
               response.setStatus(200);
            } else if (mainDict.objectForKey("MessageType").toString().equals("TokenUpdate")) {
               command.put("PushMagic", mainDict.objectForKey("PushMagic").toString());
               command.put("Token", ((NSData)mainDict.objectForKey("Token")).getBase64EncodedData());
               out.log(Level.INFO, "Token update was called with " + command);
               DeviceHandler.addDeviceToDb(command, installationID);
               response.setStatus(200);
            }
         } else if (mainDict.objectForKey("RejectionReason") != null) {
            String rejReason = mainDict.objectForKey("RejectionReason").toString();
            NSArray nsArray = (NSArray)mainDict.objectForKey("ErrorChain");
            NSDictionary errorDict = (NSDictionary)nsArray.objectAtIndex(0);
            if (!errorDict.objectForKey("ErrorCode").toString().equals("12023") && !errorDict.objectForKey("ErrorCode").toString().equals("12040")) {
               String bundleID = errorDict.objectForKey("USEnglishDescription").toString();
               ApplicationHandler.updateAppStatus(new JSONObject().put(bundleID.substring(9, bundleID.indexOf("is") - 2), rejReason), installationID);
            }
         } else if (mainDict.objectForKey("QueryResponses") != null) {
            NSDictionary deviceName = (NSDictionary)mainDict.objectForKey("QueryResponses");
            DeviceHandler.updateDeviceName(installationID, deviceName.objectForKey(deviceName.allKeys()[0]).toString());
         } else if (mainDict.objectForKey("Status") != null && mainDict.objectForKey("Status").toString().equals("Idle")) {
            performTask = true;
         } else if (mainDict.objectForKey("ManagedApplicationList") != null) {
            NSDictionary appNames = (NSDictionary)mainDict.objectForKey("ManagedApplicationList");

            for (int parser = 0; parser < appNames.allKeys().length; parser++) {
               String bundleID = appNames.allKeys()[parser];
               NSDictionary withinManagedDict = (NSDictionary)appNames.objectForKey(appNames.allKeys()[parser]);
               String status = withinManagedDict.objectForKey("Status").toString();
               command.put(bundleID, status);
            }

            ApplicationHandler.updateAppStatus(command, installationID);
         }

         command.put("UDID", mainDict.objectForKey("UDID").toString());
         if (performTask) {
            out.log(Level.INFO, "Called Perform Task with " + command.toString());
            String plist_response = null;
            JSONObject appDetails = PushManager.getFirstApp(installationID);
            DeviceHandler.addTaskAudit(installationID, "iOS", appDetails.optString("TASK", null));
            if (appDetails.optString("TASK").equals("install")) {
               String appID = appDetails.optString("APP_ID", null);
               String deviceID = DeviceHandler.getDeviceDetails(installationID).optString("DEVICE_ID", null);
               ApplicationHandler.addAppLink(appID, deviceID);
               plist_response = pushApp(
                  command, installationID, ApplicationHandler.getAppDetails(appDetails.optString("APP_ID", null)).optString("APP_STORE_ID", null)
               );
            } else if (appDetails.optString("TASK").equals("uninstall")) {
               String appID = appDetails.optString("APP_ID", null);
               String deviceID = appDetails.optString("DEVICE_ID", null);
               ApplicationHandler.removeAppLink(appID, deviceID);
               plist_response = removeApp(command, installationID, appDetails.optString("BUNDLE_ID", null));
            } else if (appDetails.optString("TASK").equals("SYNC")) {
               plist_response = getManagedApps(command, installationID);
            } else if (appDetails.optString("TASK").equals("DEVICEINFO")) {
               plist_response = deviceInfo(command);
            }

            response.setContentType("application/xml; charset=UTF-8");
            response.setContentLength(plist_response.length());
            response.getWriter().write(plist_response);
            if (appDetails.getBoolean("HASMORE")) {
               DeviceHandler.pushApps(new String[]{DeviceHandler.getDeviceDetails(installationID).optString("DEVICE_ID", null)});
            }
         }
      } catch (Exception var14) {
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));
      }
   }

   public static Document parseXmlFile(InputStream fileName) throws Exception {
      Document document = null;
      DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
      dbf.setValidating(false);
      dbf.setNamespaceAware(true);
      DocumentBuilder db = dbf.newDocumentBuilder();
      db.setEntityResolver(new EntityResolver() {
         @Override
         public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException {
            return systemId.contains("dtd") ? new InputSource(new StringReader("")) : null;
         }
      });
      return db.parse(fileName);
   }

   public static String parseRequest(HttpServletRequest request) {
      StringBuilder parsedRequest = new StringBuilder();

      try {
         BufferedReader br = new BufferedReader(new InputStreamReader(request.getInputStream()));
         String line = null;

         while ((line = br.readLine()) != null) {
            out.log(Level.INFO, line);
            parsedRequest.append(line);
         }

         br.close();
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }

      return parsedRequest.toString();
   }

   public static String pushApp(JSONObject command, String installationID, String appID) throws Exception {
      StringBuilder plistResponse = new StringBuilder();
      plistResponse.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
      plistResponse.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\"");
      plistResponse.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">");
      plistResponse.append("<plist version=\"1.0\">");
      plistResponse.append("<dict>");
      plistResponse.append("<key>Command</key>");
      plistResponse.append("<dict><key>RequestType</key><string>InstallApplication</string><key>iTunesStoreID</key><integer>");
      plistResponse.append(appID);
      plistResponse.append("</integer><key>ManagementFlags</key><integer>4</integer>");
      JSONObject mdmProps = DeviceEnrollHandler.getMPMProperties();
      if (mdmProps != null && mdmProps.has("MANAGED_APP_CONFIG") && mdmProps.getBoolean("MANAGED_APP_CONFIG")) {
         String serverName = mdmProps.get("DNS_NAME") != null ? mdmProps.optString("DNS_NAME", null) : "";
         String port = mdmProps.get("PORT") != null ? mdmProps.optString("PORT", null) : "";
         String context = IOSProfileConfigHandler.getContextPath();
         serverName = serverName + context;
         String customConfigurationEntries = "";
         HashMap<String, String> entries = DeviceHandler.getMDMDSInstance().getCustomConfigurationEntries();
         if (entries != null && !entries.isEmpty()) {
            for (String key : entries.keySet()) {
               String value = entries.get(key).toString();
               customConfigurationEntries = customConfigurationEntries + "<key>" + key + "</key><string>" + value + "</string>";
            }
         }

         plistResponse.append(
            "<key>Configuration</key><dict><key>serverName</key><string>"
               + serverName
               + "</string><key>serverPort</key><string>"
               + port
               + "</string><key>serverProtocol</key><string>https</string>"
               + customConfigurationEntries
               + "</dict>"
         );
      }

      plistResponse.append("<key>ChangeManagementState</key><string>Managed</string></dict>");
      plistResponse.append("<key>CommandUUID</key>");
      plistResponse.append("<string>" + command.optString("UDID", null) + "</string>");
      plistResponse.append("</dict>");
      plistResponse.append("</plist>");
      return plistResponse.toString();
   }

   public static String getManagedApps(JSONObject command, String installationID) throws Exception {
      StringBuilder plistResponse = new StringBuilder();
      plistResponse.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
      plistResponse.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\"");
      plistResponse.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">");
      plistResponse.append("<plist version=\"1.0\">");
      plistResponse.append("<dict>");
      plistResponse.append("<key>Command</key>");
      plistResponse.append("<dict><key>RequestType</key><string>ManagedApplicationList</string></dict>");
      plistResponse.append("<key>CommandUUID</key>");
      plistResponse.append("<string>" + command.optString("UDID", null) + "</string>");
      plistResponse.append("</dict>");
      plistResponse.append("</plist>");
      return plistResponse.toString();
   }

   public static String getInstalledApps(JSONObject command, String installationID) throws Exception {
      StringBuilder plistResponse = new StringBuilder();
      plistResponse.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
      plistResponse.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\"");
      plistResponse.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">");
      plistResponse.append("<plist version=\"1.0\">");
      plistResponse.append("<dict>");
      plistResponse.append("<key>Command</key>");
      plistResponse.append("<dict><key>RequestType</key><string>InstalledApplicationList</string></dict>");
      plistResponse.append("<key>CommandUUID</key>");
      plistResponse.append("<string>" + command.optString("UDID", null) + "</string>");
      plistResponse.append("</dict>");
      plistResponse.append("</plist>");
      return plistResponse.toString();
   }

   public static String deviceInfo(JSONObject command) {
      try {
         StringBuilder plistResponse = new StringBuilder();
         plistResponse.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
         plistResponse.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\"");
         plistResponse.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">");
         plistResponse.append("<plist version=\"1.0\">");
         plistResponse.append(
            "<dict><key>Command</key><dict><key>RequestType</key><string>DeviceInformation</string><key>Queries</key><array><string>DeviceName</string></array></dict><key>CommandUUID</key>"
         );
         plistResponse.append("<string>" + command.optString("UDID", null) + "</string>");
         plistResponse.append("</dict></plist></dict>");
         return plistResponse.toString();
      } catch (Exception var2) {
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         return null;
      }
   }

   public static String removeApp(JSONObject command, String installationID, String bundleID) throws Exception {
      StringBuilder plistResponse = new StringBuilder();
      plistResponse.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
      plistResponse.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\"");
      plistResponse.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">");
      plistResponse.append("<plist version=\"1.0\">");
      plistResponse.append("<dict>");
      plistResponse.append("<key>Command</key>");
      plistResponse.append("<dict><key>RequestType</key><string>RemoveApplication</string><key>Identifier</key><string>");
      plistResponse.append(bundleID);
      plistResponse.append("</string></dict>");
      plistResponse.append("<key>CommandUUID</key>");
      plistResponse.append("<string>" + command.optString("UDID", null) + "</string>");
      plistResponse.append("</dict>");
      plistResponse.append("</plist>");
      return plistResponse.toString();
   }

   private static class PlistDtdResolver implements EntityResolver {
      private static final String PLIST_PUBLIC_ID_1 = "-//Apple Computer//DTD PLIST 1.0//EN";
      private static final String PLIST_PUBLIC_ID_2 = "-//Apple//DTD PLIST 1.0//EN";

      PlistDtdResolver() {
      }

      @Override
      public InputSource resolveEntity(String publicId, String systemId) {
         return !"-//Apple Computer//DTD PLIST 1.0//EN".equals(publicId) && !"-//Apple//DTD PLIST 1.0//EN".equals(publicId)
            ? null
            : new InputSource(new ByteArrayInputStream(new byte[0]));
      }
   }
}
