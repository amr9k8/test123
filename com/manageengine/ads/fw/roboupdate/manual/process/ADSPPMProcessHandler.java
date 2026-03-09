package com.manageengine.ads.fw.roboupdate.manual.process;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.UpdateManager;
import java.io.File;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ADSPPMProcessHandler {
   private static ADSPPMProcessHandler instance = null;
   public static Hashtable ppmHash = UpdateManager.getProductStats();
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String xmlLocation = null;

   private ADSPPMProcessHandler() {
      parseXML();
   }

   public static ADSPPMProcessHandler getInstance() {
      if (instance == null) {
         instance = new ADSPPMProcessHandler();
      }

      return instance;
   }

   public static ADSPPMProcessHandler getNewInstance() {
      instance = new ADSPPMProcessHandler();
      return instance;
   }

   public static void setXMLLocation(String xml) {
      xmlLocation = xml;
   }

   public void setStatus(String processName) {
      ppmHash.put(processName, "true");
   }

   public String getStatus(String processName) {
      return ppmHash.get(processName).toString();
   }

   public void updateProgressBar(int progress, String message, String status) {
      if (UpdateManager.isGUI()) {
         UpdateManagerUtil.updateInstallUIProgress(progress, message, status);
      } else {
         UpdateManagerUtil.updateProgress(progress, message, status);
      }
   }

   public ADSPPMProcessInterface getProcessObject(String str) {
      String loadClass = null;

      try {
         if (ppmHash != null && ppmHash.containsKey(str)) {
            loadClass = new JSONObject(ppmHash.get(str).toString()).optString("CLASS_NAME", null);
         }
      } catch (JSONException var5) {
         logger.log(Level.INFO, "Problem while retrieving CLASS_NAME");
         var5.printStackTrace();
      }

      if (loadClass != null) {
         try {
            Class cls = Class.forName(loadClass);
            return (ADSPPMProcessInterface)cls.newInstance();
         } catch (Exception var6) {
            logger.log(Level.INFO, "Problem while loading class" + loadClass);
            var6.printStackTrace();
         }
      }

      return null;
   }

   private static void parseXML() {
      try {
         String fileHome = xmlLocation != null && !"".equals(xmlLocation)
            ? xmlLocation
            : com.adventnet.persistence.UpdateManagerUtil.getServerDir()
               + File.separator
               + com.adventnet.persistence.UpdateManagerUtil.getBackUpDir()
               + File.separator
               + "conf";
         logger.log(Level.INFO, "XML File location : " + fileHome);
         File inputFile = new File(fileHome + File.separator + "ADSPPMProcess.xml");
         if (inputFile.exists()) {
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(inputFile);
            doc.getDocumentElement().normalize();
            NodeList nList = doc.getElementsByTagName("ADSPPMProcess");

            for (int temp = 0; temp < nList.getLength(); temp++) {
               Node nNode = nList.item(temp);
               if (nNode.getNodeType() == 1) {
                  JSONObject jObj = new JSONObject();
                  Element eElement = (Element)nNode;
                  String processName = eElement.getAttributes().getNamedItem("PROCESS_NAME").getNodeValue();
                  jObj.put("CLASS_NAME", eElement.getAttributes().getNamedItem("PROCESS_IMPL_CLASS").getNodeValue());
                  jObj.put("PRIORITY_ID", eElement.getAttributes().getNamedItem("PRIORITY_ID").getNodeValue());
                  jObj.put("TIME_DELAY", eElement.getAttributes().getNamedItem("TIME_DELAY").getNodeValue());
                  ppmHash.put(processName, jObj.toString());
                  ppmHash.put(processName + "STATUS", "false");
               }
            }
         }

         logger.log(Level.INFO, "Available Processors : " + ppmHash);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Problem while Parsing XMLFile");
         var11.printStackTrace();
      }
   }
}
