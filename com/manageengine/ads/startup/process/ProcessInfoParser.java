package com.manageengine.ads.startup.process;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ProcessInfoParser {
   private static final String PROCESS = "PROCESS";
   private static final String PROCESS_PROPS = "PROCESS-PROPS";
   DocumentBuilder dBuild = null;
   Document doc = null;
   String fileName = null;
   HashMap processInfos = new HashMap();
   Properties processProperties = new Properties();

   public ProcessInfoParser(String fileName) throws Exception {
      DocumentBuilderFactory dBuildFac = DocumentBuilderFactory.newInstance();
      this.dBuild = dBuildFac.newDocumentBuilder();
      this.fileName = fileName;
      this.readXmlFile(fileName);
   }

   void readXmlFile(String fileName) throws Exception {
      this.doc = this.dBuild.parse(new File(fileName));
      Node rootNode = this.doc.getDocumentElement();
      this.updateProcessInfo(rootNode);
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
      NodeList processProps = ((Element)rootNode).getElementsByTagName("PROCESS-PROPS");
      Element processPropsElem = (Element)processProps.item(0);
      this.processProperties = this.getAttributesAsProperties(processPropsElem);
      int totProcs = processList.getLength();

      for (int i = 0; i < totProcs; i++) {
         Element proccessElem = (Element)processList.item(i);
         String processName = proccessElem.getAttribute("Name");
         Properties currentProcessProperties = this.getAttributesAsProperties(proccessElem);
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
         this.processInfos.put(processName + "Properties", currentProcessProperties);
      }
   }

   public void updateProcessUrlInfo(String address) throws Exception {
      try {
         Element rootElement = this.doc.getDocumentElement();
         NodeList nlist = rootElement.getElementsByTagName("PROCESS");

         for (int i = 0; i < nlist.getLength(); i++) {
            Element ele1 = (Element)nlist.item(i);
            NodeList nl = ele1.getElementsByTagName("COMMAND");

            for (int j = 0; j < nl.getLength(); j++) {
               Element ele2 = (Element)nl.item(j);
               NodeList nl2 = ele2.getElementsByTagName("ADDITIONALPARAMS");

               for (int k = 0; k < nl2.getLength(); k++) {
                  Element ele3 = (Element)nl2.item(k);
                  if (ele3.getAttribute("ParamName").equals("command")) {
                     String paramValue = ele3.getAttribute("ParamValue");
                     ele3.setAttribute("ParamValue", paramValue.replaceFirst("http://(.*):", "http://" + address + ":"));
                  }
               }
            }
         }

         this.writeToXMLFile(rootElement);
      } catch (Exception var13) {
         var13.printStackTrace();
         throw new Exception("Error in updating ProcessInfo.xml. ");
      }
   }

   public void writeToXMLFile(Element rootElement) {
      try {
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         trans.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(rootElement);
         FileWriter writer = new FileWriter(new File(this.fileName));
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         if (writer != null) {
            writer.flush();
            writer.close();
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public Properties getProcessProperties(String processName) {
      return (Properties)this.processInfos.get(processName + "Properties");
   }

   public Properties getProcessProperties() {
      return this.processProperties;
   }

   public HashMap getAllProcessInfos() {
      return this.processInfos;
   }

   public ArrayList getProcessInfo(String processName) {
      return (ArrayList)this.processInfos.get(processName);
   }
}
