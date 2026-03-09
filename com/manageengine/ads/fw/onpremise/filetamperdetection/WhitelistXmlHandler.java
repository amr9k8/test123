package com.manageengine.ads.fw.onpremise.filetamperdetection;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public class WhitelistXmlHandler {
   private static final Logger LOGGER = Logger.getLogger(WhitelistXmlHandler.class.getName());
   private static String buildDirPath = null;
   private static JSONArray whitelistedFileList = null;
   private static Map<String, String> excludeDir = new HashMap<>();

   public static void main(String[] args) throws Exception {
      int buildPathCount = Integer.parseInt(args[0]);

      for (int i = buildPathCount + 1; i < args.length; i++) {
         excludeDir.put(args[i], args[i]);
         LOGGER.log(Level.INFO, "EXCLUDE_DIR_ARGS - " + args[i]);
      }

      for (int i = 1; i < buildPathCount + 1; i++) {
         buildDirPath = args[i];
         LOGGER.log(Level.INFO, "ARGS_PATH - " + buildDirPath);
         File buildDir = new File(buildDirPath);
         if (!buildDir.exists()) {
            throw new IllegalStateException("Invalid path, please check ant.properties");
         }

         whitelistedFileList = new JSONArray();
         scanDirectory(buildDirPath);
      }
   }

   private static void scanDirectory(String dir) {
      try {
         String xmlPath = dir + File.separator + "conf" + File.separator + "adsf" + File.separator + "ADSWhitelist.xml";
         String whitelistExtensions = getWhitelistExtensions(xmlPath);
         scanDirectory(dir, whitelistExtensions);
         handleXMLChanges(xmlPath);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   private static void scanDirectory(String dir, String whitelistExtensions) {
      try {
         File directory = new File(dir);
         String[] childEntries = directory.list();
         if (childEntries.length > 0) {
            for (int iter = 0; iter < childEntries.length; iter++) {
               String childEntry = childEntries[iter];
               int extIndex = childEntry.lastIndexOf(46);
               File childType = new File(dir + File.separator + childEntry);
               if (childType.isDirectory()) {
                  if (!excludeDir.containsKey(childEntry)) {
                     scanDirectory(dir + File.separator + childEntry, whitelistExtensions);
                  }
               } else if (extIndex != -1 && whitelistExtensions != null && Pattern.matches(whitelistExtensions, childEntry.substring(extIndex))) {
                  String fullFileName = new File(dir.substring(buildDirPath.length()) + File.separator + childEntry).toString();
                  String filePath = "";
                  String formattedFilePath = null;
                  if (!new File(fullFileName).getParent().toString().equalsIgnoreCase(File.separator)) {
                     filePath = new File(fullFileName).getParent();
                     formattedFilePath = filePath.replace("/", "\\");
                  }

                  String checksum = FileTamperDetectionUtil.getFileChecksum(buildDirPath, fullFileName);
                  String fileSize = FileTamperDetectionUtil.getFileSize(buildDirPath, fullFileName);
                  String whitelistid = "FwFileTamperDetectionWhitelistedFiles:FILE_ID:" + filePath.replace(File.separator, "") + childEntry.replace(".", "");
                  JSONObject rowDataAsJSON = new JSONObject();
                  rowDataAsJSON.put("WHITELIST_ID", whitelistid);
                  rowDataAsJSON.put("FILE_NAME", childEntry);
                  rowDataAsJSON.put("FILE_PATH", formattedFilePath);
                  rowDataAsJSON.put("CHECKSUM", checksum);
                  rowDataAsJSON.put("FILE_SIZE", fileSize);
                  whitelistedFileList.put(rowDataAsJSON);
               }
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.INFO, "Exception in scanDirectory()", (Throwable)var16);
      }
   }

   private static void handleXMLChanges(String xmlFileName) throws ParserConfigurationException, IOException, SAXException, TransformerException, Exception {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      File xmlFile = new File(xmlFileName);
      File updatedChangesXmlFile = new File(xmlFileName);
      Document changesXmlDocument = factory.newDocumentBuilder().parse(xmlFile);
      NodeList nodeList = changesXmlDocument.getElementsByTagName("FileTamperDetection");
      Node parentTag = nodeList.item(0);

      for (int i = 0; i < whitelistedFileList.length(); i++) {
         Element WhitelistedFiles = changesXmlDocument.createElement("FwFileTamperDetectionWhitelistedFiles");
         WhitelistedFiles.setAttribute("FILE_ID", whitelistedFileList.getJSONObject(i).optString("WHITELIST_ID", null));
         WhitelistedFiles.setAttribute("FILE_NAME", whitelistedFileList.getJSONObject(i).optString("FILE_NAME", null));
         WhitelistedFiles.setAttribute("FILE_PATH", whitelistedFileList.getJSONObject(i).optString("FILE_PATH", null));
         WhitelistedFiles.setAttribute("CHECKSUM", whitelistedFileList.getJSONObject(i).optString("CHECKSUM", null));
         WhitelistedFiles.setAttribute("FILE_SIZE", whitelistedFileList.getJSONObject(i).optString("FILE_SIZE", null));
         parentTag.appendChild(WhitelistedFiles);
      }

      writeToFile(changesXmlDocument, updatedChangesXmlFile);
   }

   private static String getWhitelistExtensions(String extension_path) throws Exception {
      String whitelistExtension = null;

      try {
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(new FileInputStream(extension_path));
         NodeList nodeList = doc.getElementsByTagName("FwFileTamperDetectionParams");

         for (int i = 0; i < nodeList.getLength(); i++) {
            Node processNode = nodeList.item(i);
            if (processNode.getAttributes().getNamedItem("PARAM_NAME").getNodeValue().equalsIgnoreCase("WHITELIST_EXTENSION_PATTERN")) {
               whitelistExtension = processNode.getAttributes().getNamedItem("PARAM_VALUE").getNodeValue();
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception in getWhitelistExtensions()", (Throwable)var8);
      }

      return whitelistExtension;
   }

   private static void writeToFile(Document xmlDocument, File xmlFile) throws TransformerException, IOException {
      TransformerFactory fac = TransformerFactory.newInstance();
      Transformer trans = fac.newTransformer();
      trans.setOutputProperty("indent", "yes");
      DOMSource domSource = new DOMSource(xmlDocument);
      FileWriter writer = new FileWriter(xmlFile);
      StreamResult streamResult = new StreamResult(writer);
      trans.transform(domSource, streamResult);
      if (writer != null) {
         writer.flush();
         writer.close();
      }
   }
}
