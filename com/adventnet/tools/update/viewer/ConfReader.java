package com.adventnet.tools.update.viewer;

import com.adventnet.tools.update.util.Criteria;
import com.adventnet.tools.update.util.EnhancedFileFilter;
import com.adventnet.tools.update.util.GroupingFunction;
import java.io.File;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ConfReader {
   private Element rootElement = null;
   private ArrayList baseNodeIDs = new ArrayList();
   private Hashtable idVsDispName = new Hashtable();
   private Hashtable idVsElement = new Hashtable();
   private Hashtable idVsFileFilter = new Hashtable();
   private GroupingFunction grFunction = null;
   private Hashtable filesToExtract = new Hashtable();
   private ArrayList docNodeProps = new ArrayList();

   public static void main(String[] args) throws Exception {
      new ConfReader(new File("./conf/QueryPatch.xml"));
   }

   public ConfReader(File confFile) throws Exception {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.parse(confFile);
      this.rootElement = doc.getDocumentElement();
      NodeList children = this.rootElement.getChildNodes();

      for (int i = 0; i < children.getLength(); i++) {
         Node node = children.item(i);
         if (node.getNodeType() == 1) {
            if (node.getNodeName().equals("ExtractFiles")) {
               this.visitExtractFilesNode((Element)node);
            } else if (node.getNodeName().equals("BaseNode")) {
               this.visitBaseNode((Element)node);
            } else if (node.getNodeName().equals("DocumentNode")) {
               this.visitDocumentNode((Element)node);
            } else if (node.getNodeName().equals("GroupingFunction")) {
               this.grFunction = this.visitAndGetGroupingFunction((Element)node);
            }
         }
      }
   }

   public Node getRootNode() {
      return this.rootElement;
   }

   public String[] getBaseNodeIDs() {
      return this.baseNodeIDs.toArray(new String[0]);
   }

   public Hashtable getFilesToExtract() {
      return this.filesToExtract;
   }

   public DocumentNodeProps[] getDocumentNodeProps() {
      return this.docNodeProps.toArray(new DocumentNodeProps[0]);
   }

   public String getDisplayName(String id) {
      return (String)this.idVsDispName.get(id);
   }

   public EnhancedFileFilter getFileFilter(String baseNodeID) {
      return (EnhancedFileFilter)this.idVsFileFilter.get(baseNodeID);
   }

   public GroupingFunction getGroupingFunction() {
      return this.grFunction;
   }

   private Object instantiateClass(String className, String defaultClass) {
      Object obj = null;
      if (className != null && !className.equals("")) {
         try {
            obj = Class.forName(className).newInstance();
            this.log("Instantiated : " + className);
            return obj;
         } catch (Exception var7) {
            System.err.println("Error while instantiating class [ " + className + " ]. Trying to instantiate default class");
            var7.printStackTrace();

            try {
               obj = Class.forName(defaultClass).newInstance();
               this.log("Instantiated : " + className);
               return obj;
            } catch (Exception var6) {
               System.err.println("Error while instantiating default class [ " + defaultClass + " ].");
               var6.printStackTrace();
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private void visitExtractFilesNode(Element element) {
      NodeList children = element.getChildNodes();

      for (int i = 0; i < children.getLength(); i++) {
         Node childNode = children.item(i);
         if (childNode.getNodeType() == 1 && childNode.getNodeName().equals("FileSet")) {
            NamedNodeMap attrs = childNode.getAttributes();
            String extractDir = null;

            for (int j = 0; j < attrs.getLength(); j++) {
               Attr attr = (Attr)attrs.item(j);
               if (attr.getName().equals("ExtractDir")) {
                  extractDir = attr.getValue();
               }
            }

            if (extractDir == null) {
               System.err.println("The Extract Dir Attribute cannot be null");
            } else {
               NodeList tempChildren = childNode.getChildNodes();
               ArrayList list = (ArrayList)this.filesToExtract.get(extractDir);
               if (list == null) {
                  list = new ArrayList();
               }

               for (int k = 0; k < tempChildren.getLength(); k++) {
                  Node tempChild = tempChildren.item(k);
                  if (tempChild.getNodeType() == 1 && tempChild.getNodeName().equals("File")) {
                     NodeList tList = tempChild.getChildNodes();

                     for (int l = 0; l < tList.getLength(); l++) {
                        list.add(tList.item(l).getNodeValue());
                        if (tList.item(l).getNodeType() == 1) {
                           list.add(tList.item(l).getNodeName());
                        }
                     }
                  }
               }

               this.filesToExtract.put(extractDir, list);
            }
         }
      }
   }

   private void visitBaseNode(Element element) {
      NamedNodeMap attribs = element.getAttributes();
      String id = null;
      String dispName = null;

      for (int i = 0; i < attribs.getLength(); i++) {
         Attr attr = (Attr)attribs.item(i);
         if (attr.getName().equals("ID")) {
            id = attr.getValue();
            this.baseNodeIDs.add(id);
            this.idVsElement.put(id, element);
            NodeList children = element.getChildNodes();

            for (int j = 0; j < children.getLength(); j++) {
               Node childNode = children.item(j);
               if (childNode.getNodeType() == 1) {
                  Element tempElement = (Element)childNode;
                  if (tempElement.getTagName().equals("Filter")) {
                     EnhancedFileFilter filter = this.visitAndGetFilter(tempElement);
                     if (filter != null) {
                        this.idVsFileFilter.put(id, filter);
                     }
                  }
               }
            }
         } else if (attr.getName().equals("DisplayName")) {
            dispName = attr.getValue();
         }
      }

      if (dispName == null) {
         this.idVsDispName.put(id, id);
      } else {
         this.idVsDispName.put(id, dispName);
      }
   }

   private void visitDocumentNode(Element element) {
      NamedNodeMap attrs = element.getAttributes();
      String id = null;
      String desc = null;
      String dispName = null;
      String fileToExtract = null;
      String dirToExtract = null;
      Properties miscProps = new Properties();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("ID")) {
            id = attr.getValue();
         } else if (attr.getName().equals("DisplayName")) {
            dispName = attr.getValue();
         } else if (attr.getName().equals("Description")) {
            desc = attr.getValue();
         } else if (attr.getName().equals("File")) {
            fileToExtract = attr.getValue();
         } else if (attr.getName().equals("ExtractDir")) {
            dirToExtract = attr.getValue();
         } else {
            miscProps.setProperty(attr.getName(), attr.getValue());
         }
      }

      if (id == null) {
         System.err.println("The ID field is null in the Document Node");
      } else {
         DocumentNodeProps dnp = new DocumentNodeProps(id, dispName, fileToExtract);
         dnp.setDescription(desc);
         dnp.setMiscProperties(miscProps);
         this.docNodeProps.add(dnp);
      }
   }

   private EnhancedFileFilter visitAndGetFilter(Element element) {
      NamedNodeMap attribs = element.getAttributes();
      String className = null;
      EnhancedFileFilter filter = null;

      for (int i = 0; i < attribs.getLength(); i++) {
         Attr attr = (Attr)attribs.item(i);
         if (attr.getName().equals("ClassName")) {
            className = attr.getValue();
         }
      }

      filter = (EnhancedFileFilter)this.instantiateClass(className, "com.adventnet.tools.update.util.EnhancedFileFilter");
      if (filter == null) {
         return null;
      } else {
         Criteria crit = null;
         NodeList children = element.getChildNodes();

         for (int ix = 0; ix < children.getLength(); ix++) {
            Node childNode = children.item(ix);
            if (childNode.getNodeType() == 1) {
               Element tempElement = (Element)childNode;
               if (tempElement.getTagName().equals("Criteria")) {
                  crit = this.visitAndGetCriteria(tempElement);
               }
            }
         }

         filter.setCriteria(crit);
         return filter;
      }
   }

   private Criteria visitAndGetCriteria(Element element) {
      NamedNodeMap attrs = element.getAttributes();
      String className = null;
      Criteria crit = null;

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("ClassName")) {
            className = attr.getValue();
         }
      }

      crit = (Criteria)this.instantiateClass(className, "com.adventnet.tools.update.util.Criteria");
      if (crit == null) {
         return null;
      } else {
         NodeList children = element.getChildNodes();

         for (int ix = 0; ix < children.getLength(); ix++) {
            Node childNode = children.item(ix);
            if (childNode.getNodeType() == 1) {
               NamedNodeMap tempAttrs = childNode.getAttributes();
               String key = null;
               String action = null;

               for (int j = 0; j < tempAttrs.getLength(); j++) {
                  Attr attr = (Attr)tempAttrs.item(j);
                  if (attr.getName().equals("Key")) {
                     key = attr.getValue();
                  } else if (attr.getName().equals("Action")) {
                     action = attr.getValue();
                  }

                  crit.addCriterion(key, action);
               }
            }
         }

         this.log("Crit : " + crit);
         return crit;
      }
   }

   private GroupingFunction visitAndGetGroupingFunction(Element element) {
      NodeList children = element.getChildNodes();
      ArrayList groupNames = new ArrayList();
      ArrayList filterNames = new ArrayList();
      NamedNodeMap attribs = element.getAttributes();
      String className = null;

      for (int i = 0; i < attribs.getLength(); i++) {
         Attr attr = (Attr)attribs.item(i);
         if (attr.getName().equals("ClassName")) {
            className = attr.getValue();
         }
      }

      for (int ix = 0; ix < children.getLength(); ix++) {
         Node childNode = children.item(ix);
         if (childNode.getNodeType() == 1 && childNode.getNodeName().equals("Group")) {
            String groupName = null;
            NamedNodeMap attrs = childNode.getAttributes();

            for (int j = 0; j < attrs.getLength(); j++) {
               Attr attr = (Attr)attrs.item(j);
               if (attr.getName().equals("Key")) {
                  groupName = attr.getValue();
               }
            }

            NodeList tempChildren = childNode.getChildNodes();

            for (int jx = 0; jx < tempChildren.getLength(); jx++) {
               Node tempChild = tempChildren.item(jx);
               if (tempChild.getNodeType() == 1 && tempChild.getNodeName().equals("Filter")) {
                  EnhancedFileFilter filter = this.visitAndGetFilter((Element)tempChild);
                  if (groupName != null && filter != null) {
                     groupNames.add(groupName);
                     filterNames.add(filter);
                  }
               }
            }
         }
      }

      GroupingFunction gf = (GroupingFunction)this.instantiateClass(className, "com.adventnet.tools.update.util.GroupingFunction");
      gf.setFilters(groupNames, filterNames);
      return gf;
   }

   private void log(String message) {
   }
}
