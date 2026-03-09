package com.manageengine.ads.startup.trayicon;

import java.io.File;
import java.util.ArrayList;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class TrayIconInfoParser {
   private static final String TRAYICON_PROPS = "TRAYICON-PROPS";
   private static final String TRAYICON_MENU = "TRAYICON-MENU";
   DocumentBuilder dBuild = null;
   Document doc = null;
   Properties trayIconInfo = new Properties();

   public TrayIconInfoParser(String fileName) throws Exception {
      DocumentBuilderFactory dBuildFac = DocumentBuilderFactory.newInstance();
      this.dBuild = dBuildFac.newDocumentBuilder();
      this.readXmlFile(fileName);
   }

   void readXmlFile(String fileName) throws Exception {
      this.doc = this.dBuild.parse(new File(fileName));
      Node rootNode = this.doc.getDocumentElement();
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

   public Properties getTrayIconInfo() {
      return this.trayIconInfo;
   }
}
