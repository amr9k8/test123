package com.adventnet.start;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class TrayIconInfoParser {
   private static final String PROCESS = "PROCESS";
   private static final String TRAYICON_PROPS = "TRAYICON-PROPS";
   private static final String TRAYICON_MENU = "TRAYICON-MENU";
   DocumentBuilder dBuild = null;
   Document doc = null;
   HashMap processInfos = new HashMap();
   Properties trayIconInfo = new Properties();

   public TrayIconInfoParser(String fileName) throws Exception {
      DocumentBuilderFactory dBuildFac = DocumentBuilderFactory.newInstance();
      this.dBuild = dBuildFac.newDocumentBuilder();
      this.readXmlFile(fileName);
   }

   void readXmlFile(String fileName) throws Exception {
      this.doc = this.dBuild.parse(new File(fileName));
      Node rootNode = this.doc.getDocumentElement();
      this.updateProcessInfo(rootNode);
      this.updateTrayIconInfo(rootNode);
   }

   void updateTrayIconInfo(Node rootNode) {
      NodeList trayIconProps = ((Element)rootNode).getElementsByTagName("TRAYICON-PROPS");
      Element trayIconPropsElem = (Element)trayIconProps.item(0);
      this.trayIconInfo = this.getAttributesAsProperties(trayIconPropsElem);
      NodeList trayIconMenuList = ((Element)rootNode).getElementsByTagName("TRAYICON-MENU");
      Element trayIconMenuElem = (Element)trayIconMenuList.item(0);
      NodeList trayIconMenuItemList = trayIconMenuElem.getElementsByTagName("MENUITEM");
      ArrayList menus = new ArrayList();

      for (int i = 0; i < trayIconMenuItemList.getLength(); i++) {
         Element trayIconMenuItem = (Element)trayIconMenuItemList.item(i);
         Properties trayIconMenuItemProps = this.getAttributesAsProperties(trayIconMenuItem);
         menus.add(trayIconMenuItemProps);
      }

      this.trayIconInfo.put("Menu", menus);
   }

   public Properties getAttributesAsProperties(Element ele) {
      Properties props = new Properties();
      NamedNodeMap nnMap = ele.getAttributes();

      for (int i = 0; i < nnMap.getLength(); i++) {
         Node node = nnMap.item(i);
         props.setProperty(node.getNodeName(), node.getNodeValue());
      }

      return props;
   }

   void updateProcessInfo(Node rootNode) {
      NodeList processList = ((Element)rootNode).getElementsByTagName("PROCESS");
      int totProcs = processList.getLength();

      for (int i = 0; i < totProcs; i++) {
         Element proccessElem = (Element)processList.item(i);
         String processName = proccessElem.getAttribute("Name");
         NodeList commandList = proccessElem.getElementsByTagName("COMMAND");
         int totComms = commandList.getLength();
         ArrayList commands = new ArrayList(totComms);

         for (int j = 0; j < totComms; j++) {
            Element commElem = (Element)commandList.item(j);
            Properties commandStruct = this.getAttributesAsProperties(commElem);
            String originalCommand = new String();
            ArrayList envVaribles = new ArrayList();
            Properties additionalParams = new Properties();
            NodeList comms = commElem.getChildNodes();
            int totCommands = comms.getLength();

            for (int k = 0; k < totCommands; k++) {
               Node comm = comms.item(k);
               if (comm.getNodeType() == 4) {
                  originalCommand = comms.item(k).getNodeValue();
               }

               if (comm.getNodeName().equals("ENVIRONMENT-VARIABLE")) {
                  String envVar = ((Element)comm).getAttribute("Variable");
                  envVaribles.add(envVar);
               }

               if (comm.getNodeName().equals("ADDITIONALPARAMS")) {
                  String paramName = ((Element)comm).getAttribute("ParamName");
                  String paramValue = ((Element)comm).getAttribute("ParamValue");
                  additionalParams.setProperty(paramName, paramValue);
               }
            }

            commandStruct.setProperty("OriginalCommand", originalCommand);
            commandStruct.put("EnvironmentVariables", envVaribles);
            commandStruct.put("AdditionalParams", additionalParams);
            commands.add(commandStruct);
         }

         this.processInfos.put(processName, commands);
      }
   }

   public Properties getTrayIconInfo() {
      return this.trayIconInfo;
   }

   public HashMap getAllProcessInfos() {
      return this.processInfos;
   }

   public ArrayList getProcessInfo(String processName) {
      return (ArrayList)this.processInfos.get(processName);
   }

   public static void main(String[] args) throws Exception {
      TrayIconInfoParser parser = new TrayIconInfoParser(args[0]);

      for (Properties command : parser.getProcessInfo(args[1])) {
         System.out.println("command " + command);
         System.out.println("");
      }

      System.out.println("parser.getTrayIconInfo " + parser.getTrayIconInfo());
   }
}
