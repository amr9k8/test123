package com.adventnet.rss.xml;

import java.io.File;
import java.io.InputStream;
import java.io.Serializable;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class XMLReader implements Serializable {
   private Element rootElement = null;
   private NodeList rootNodeList = null;

   public XMLReader(InputStream inputStream) {
      this();
   }

   public XMLReader() {
   }

   public XMLReader(String fileName) {
      this(new File(fileName));
   }

   public XMLReader(File file) {
      this();

      try {
         this.parse(file);
      } catch (Exception var3) {
         System.out.println("Exception while parsing XML Data:" + var3.getMessage());
         var3.printStackTrace();
      }
   }

   private void parse(File source) throws Exception {
      try {
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(source);
         Element rootElement = doc.getDocumentElement();
         this.rootNodeList = rootElement.getChildNodes();
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private void processNodeList(NodeList nodeList) {
      try {
         if (nodeList == null) {
            return;
         }

         int nodeList_length = nodeList.getLength();

         for (int i = 0; i < nodeList_length; i++) {
            Node pr_node = nodeList.item(i);
            this.processNode(pr_node);
            NodeList pr_node_list = pr_node.getChildNodes();
            this.processNodeList(pr_node_list);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private void processNode(Node node) {
      try {
         short nodeType = node.getNodeType();
         if (nodeType == 3) {
            String value = node.getNodeValue();
            if (value.equals("")) {
               Node parentNode = node.getParentNode();
               if (parentNode != null) {
                  parentNode.removeChild(node);
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public NodeList getRootNodeList() {
      return this.rootNodeList;
   }
}
