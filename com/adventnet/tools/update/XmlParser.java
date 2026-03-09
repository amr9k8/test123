package com.adventnet.tools.update;

import com.adventnet.tools.update.installer.CustomPatchStateTracker;
import com.adventnet.tools.update.installer.CustomPatchValidator;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class XmlParser {
   private XmlData xmlData = null;
   private UpdateData updateData = null;
   private boolean isInvokedFromPatchCreation;
   private static final Logger LOGGER = Logger.getLogger(XmlParser.class.getName());

   public XmlParser(String filename) {
      this(filename, false);
   }

   public XmlParser(String fileName, boolean validateDTD) {
      this(fileName, validateDTD, false);
   }

   public XmlParser(String fileName, boolean validateDTD, boolean isInvokedFromPatchCreation) {
      try {
         this.isInvokedFromPatchCreation = isInvokedFromPatchCreation;
         if (validateDTD) {
            this.callTransformer(fileName);
         }

         FileInputStream fis = new FileInputStream(fileName);
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         docBuilderFactory.setValidating(validateDTD);
         docBuilderFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
         docBuilderFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
         if (validateDTD) {
            docBuilder.setErrorHandler(new ErrorHandler() {
               @Override
               public void warning(SAXParseException exception) throws SAXException {
                  if (XmlParser.this.isReadMeError(exception.getMessage()) || !exception.getMessage().contains("must be declared")) {
                     throw exception;
                  }
               }

               @Override
               public void fatalError(SAXParseException exception) throws SAXException {
                  if (XmlParser.this.isReadMeError(exception.getMessage()) || !exception.getMessage().contains("must be declared")) {
                     throw exception;
                  }
               }

               @Override
               public void error(SAXParseException exception) throws SAXException {
                  if (XmlParser.this.isReadMeError(exception.getMessage()) || !exception.getMessage().contains("must be declared")) {
                     throw exception;
                  }
               }
            });
         }

         Document doc = docBuilder.parse(fis);
         this.xmlData = new XmlData();
         Element rootNode = doc.getDocumentElement();
         this.processNodeDetails(rootNode);
         Vector vec = this.xmlData.getFileGroups();
         fis.close();
      } catch (Exception var10) {
         var10.printStackTrace();
         throw new IllegalArgumentException(var10);
      }
   }

   public XmlParser(InputStream stream) {
      try {
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(stream);
         this.xmlData = new XmlData();
         Element rootNode = doc.getDocumentElement();
         this.processNodeDetails(rootNode);
         Vector vec = this.xmlData.getFileGroups();
         stream.close();
      } catch (Exception var7) {
         var7.printStackTrace();
         throw new IllegalArgumentException(var7);
      }
   }

   void processNodeDetails(Node node) throws Exception {
      String nodeName = null;
      if (node.getNodeType() == 1) {
         nodeName = node.getNodeName();
         if (nodeName.equals("xmlData")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }
         } else if (nodeName.equals("patchDetails")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("patchDescription")) {
                     Node patchDescNode = childNode.getFirstChild();
                     if (patchDescNode != null) {
                        String patchDesc = patchDescNode.getNodeValue();
                        if (patchDesc != null) {
                           this.xmlData.setPatchDescription(patchDesc);
                        }
                     }
                  } else if (childNode.getNodeName().equals("productName")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setProductName(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("productVersion")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setProductVersion(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("displayName")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchDisplayName(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("productID")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setProductID(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("feature")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setFeatureName(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("patchType")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchType(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("patchContentType")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchContentType(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("patchVersion")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchVersion(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("patchReadme")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchReadme(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("LOCALEREADME")) {
                     this.xmlData.setLocaleSpecificReadme(childNode);
                  } else if (childNode.getNodeName().equals("patchReadmeUrl")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setPatchReadmeUrl(prdNode.getNodeValue());
                        this.xmlData.setReadMeType(3);
                     }
                  } else if (childNode.getNodeName().equals("patchReadmeFileUrl")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null && prdNode.getNodeValue().equals("true")) {
                        this.xmlData.setReadMeType(2);
                     }
                  } else if (childNode.getNodeName().equals("readme-files")) {
                     NamedNodeMap attributes = childNode.getAttributes();
                     Map<String, ReadMeHandler> versionVsReadMe = new HashMap<>();
                     NodeList children = childNode.getChildNodes();

                     for (int i = 0; i < children.getLength(); i++) {
                        Node fileNode = children.item(i);
                        if (fileNode.getNodeName().equals("readme")) {
                           this.processReadMe(fileNode, versionVsReadMe);
                        }
                     }

                     if (!versionVsReadMe.containsKey("default")) {
                        throw new IllegalArgumentException("Default readme is missing. Hint:: Create readme with default true under readme-files tag.");
                     }

                     this.xmlData.setReadMe(versionVsReadMe);
                  } else if (childNode.getNodeName().equals("region")) {
                     Node prdNode = childNode.getFirstChild();
                     if (prdNode != null) {
                        this.xmlData.setRegion(prdNode.getNodeValue());
                     }
                  } else if (childNode.getNodeName().equals("productCompatibility")) {
                     ArrayList list = this.getFeatureCompatibility(childNode);
                     this.xmlData.setFeatureCompatibility(list);
                  } else if (childNode.getNodeName().equals("jarCompatibility")) {
                     NodeList list = childNode.getChildNodes();
                     int listLen = list.getLength();
                     int length = 0;
                     String subfilename = null;

                     HashMap hash;
                     for (hash = new HashMap(); length < listLen; length++) {
                        Node subChild = list.item(length);
                        subfilename = subChild.getNodeName();
                        String jarName = null;
                        HashMap property = null;
                        if (subfilename.equals("compJarName")) {
                           jarName = ((Element)subChild).getAttribute("name");
                           NodeList subchildList = subChild.getChildNodes();
                           int len = subchildList.getLength();
                           int count = 0;
                           String versionChild = null;

                           for (property = new HashMap(); count < len; count++) {
                              Node subChildNode = subchildList.item(count);
                              versionChild = subChildNode.getNodeName();
                              String propertyName = null;
                              String propertyValue = null;
                              if (versionChild.equals("property")) {
                                 propertyName = ((Element)subChildNode).getAttribute("name");
                                 propertyValue = ((Element)subChildNode).getAttribute("value");
                              }

                              if (propertyName != null && propertyValue != null) {
                                 property.put(propertyName, propertyValue);
                              }
                           }

                           hash.put(jarName, property);
                        }
                     }

                     this.xmlData.setJarCompatible(hash);
                  } else if (childNode.getNodeName().equals("customPatchValidator")) {
                     CustomPatchValidator cpv = new CustomPatchValidator(childNode);
                     this.xmlData.setCustomPatchValidator(cpv);
                  } else if (childNode.getNodeName().equals("resourceFile")) {
                     this.xmlData.setResourceFile(childNode.getFirstChild().getNodeValue());
                  } else if (childNode.getNodeName().equals("autoCloseOnSuccess")) {
                     this.xmlData.setAutoClose(Boolean.valueOf(childNode.getFirstChild().getNodeValue()));
                  } else if (childNode.getNodeName().equals("autoCloseDelay")) {
                     this.xmlData.setAutoCloseDelay(Long.parseLong(childNode.getFirstChild().getNodeValue()));
                  } else if (childNode.getNodeName().equals("patchStateTracker")) {
                     CustomPatchStateTracker customPatchStateTracker = new CustomPatchStateTracker(childNode);
                     this.xmlData.setCustomPatchStateTracker(customPatchStateTracker);
                  } else if (childNode.getNodeName().equals("hotSwapHandler")) {
                     this.xmlData.setHotSwapHandler(childNode.getAttributes().getNamedItem("name").getNodeValue());
                     NodeList dependentClassPathNodes = ((Element)childNode).getElementsByTagName("dependentClassPath");
                     if (dependentClassPathNodes != null) {
                        List<String> dependentClassesList = new ArrayList<>();

                        for (int ix = 0; ix < dependentClassPathNodes.getLength(); ix++) {
                           dependentClassesList.add(dependentClassPathNodes.item(ix).getFirstChild().getNodeValue());
                        }

                        this.xmlData.setHotSwapHandlerDependents(dependentClassesList);
                     }
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("CleanUp")) {
            NodeList childList = node.getChildNodes();
            Map<String, Properties> cleanUpMap = new TreeMap<>();

            for (int ix = 0; ix < childList.getLength(); ix++) {
               Node fileNode = childList.item(ix);
               if (fileNode.getNodeName().equals("file") || fileNode.getNodeName().equals("regex")) {
                  NamedNodeMap attributes = fileNode.getAttributes();
                  String filePath = attributes.getNamedItem("path") != null ? attributes.getNamedItem("path").getNodeValue() : "";
                  String setWriteAttribute = attributes.getNamedItem("setWritable") != null ? attributes.getNamedItem("setWritable").getNodeValue() : "false";
                  Properties props = new Properties();
                  props.setProperty("setWritable", setWriteAttribute);
                  props.setProperty("isRegex", Boolean.toString(fileNode.getNodeName().equals("regex")));
                  cleanUpMap.put(filePath, props);
               }
            }

            if (!cleanUpMap.isEmpty()) {
               this.xmlData.setCleanUpFiles(cleanUpMap);
            }
         } else if (nodeName.equals("context")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }
         } else if (nodeName.equals("updation")) {
            this.updateData = new UpdateData();
            this.updateData.setContextName(((Element)node).getAttribute("context"));
            this.updateData.setContextReadme(((Element)node).getAttribute("readme"));
            this.updateData.setContextType(((Element)node).getAttribute("type"));
            this.updateData.setContextDescription(((Element)node).getAttribute("details"));
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }

            Vector dependencyContext = new Vector();
            Vector depenVector = this.xmlData.getDependencyContext();
            int desize = depenVector.size();

            for (int l = 0; l < desize; l++) {
               dependencyContext.addElement(depenVector.elementAt(l));
            }

            this.updateData.setDependencyContext(dependencyContext);
            Vector vector = new Vector();
            Vector oldVector = this.xmlData.getFileGroups();
            int vecSize = oldVector.size();

            for (int ixx = 0; ixx < vecSize; ixx++) {
               vector.addElement(oldVector.elementAt(ixx));
            }

            this.updateData.setContextVector(vector);
            ArrayList newList = new ArrayList();
            ArrayList list = this.xmlData.getNewFileGroup();
            int nsize = list.size();

            for (int n = 0; n < nsize; n++) {
               newList.add(list.get(n));
            }

            this.updateData.setNewFileGroup(newList);
            ArrayList zipList = new ArrayList();
            ArrayList zlist = this.xmlData.getZipFileGroup();
            int zsize = zlist.size();

            for (int n = 0; n < zsize; n++) {
               zipList.add(zlist.get(n));
            }

            this.updateData.setZipFileGroup(zipList);
            Object[] preArray = new Object[0];
            Object[] obj = this.xmlData.getPreInstallClasses();
            int count = obj.length;

            for (int j = 0; j < count; j += 4) {
               Object className = obj[j];
               Object depenClassName = obj[j + 1];
               Object depenClassPath = obj[j + 2];
               Object classProp = obj[j + 3];
               int len = preArray.length;
               Object[] tmp = new Object[len + 4];
               System.arraycopy(obj, 0, tmp, 0, len);
               tmp[len] = className;
               tmp[len + 1] = depenClassName;
               tmp[len + 2] = depenClassPath;
               tmp[len + 3] = classProp;
               preArray = tmp;
            }

            this.updateData.setPreInstallArray(preArray);
            Object[] postArray = new Object[0];
            Object[] pobj = this.xmlData.getPostInstallClasses();
            int pcount = pobj.length;

            for (int k = 0; k < pcount; k += 4) {
               Object className = pobj[k];
               Object depenClassName = pobj[k + 1];
               Object depenClassPath = pobj[k + 2];
               Object classProp = pobj[k + 3];
               int len = postArray.length;
               Object[] tmp = new Object[len + 4];
               System.arraycopy(pobj, 0, tmp, 0, len);
               tmp[len] = className;
               tmp[len + 1] = depenClassName;
               tmp[len + 2] = depenClassPath;
               tmp[len + 3] = classProp;
               postArray = tmp;
            }

            this.updateData.setPostInstallArray(postArray);
            this.xmlData.getContextTable().put(this.updateData.getContextName(), this.updateData);
            this.xmlData.getFileGroups().clear();
            this.xmlData.getNewFileGroup().clear();
            this.xmlData.getZipFileGroup().clear();
            this.xmlData.getDependencyContext().clear();
            this.xmlData.setPreInstallClasses(new Object[0]);
            this.xmlData.setPostInstallClasses(new Object[0]);
         } else if (nodeName.equals("eula")) {
            Map<String, String> eulaMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            NodeList fileList = node.getChildNodes();

            for (int ixx = 0; ixx < fileList.getLength(); ixx++) {
               Node fileNode = fileList.item(ixx);
               if (fileNode.getNodeName().equals("file")) {
                  Node filePath = fileNode.getAttributes().getNamedItem("path");
                  Node editionNode = fileNode.getAttributes().getNamedItem("edition");
                  if (filePath == null) {
                     throw new IllegalArgumentException("License path (\"path\" attribute) should be provided for file node in eula");
                  }

                  String file = filePath.getNodeValue();
                  String edition = "";
                  if (file == null || file.trim().isEmpty()) {
                     throw new IllegalArgumentException("License path (\"path\" attribute) value should not be null or empty for file node in eula");
                  }

                  if (editionNode != null) {
                     edition = editionNode.getNodeValue();
                  }

                  if (edition == null || edition.trim().isEmpty()) {
                     edition = "default";
                  }

                  eulaMap.put(edition, file);
               }
            }

            if (!eulaMap.containsKey("default")) {
               throw new IllegalArgumentException(
                  "Default EULA file is not specified for the context ::"
                     + this.updateData.getContextName()
                     + " Hint:: Add a EULA filePath without edition "
                     + "attribute"
               );
            }

            this.updateData.setEula(eulaMap);
         } else if (nodeName.equals("dependency")) {
            NodeList preList = node.getChildNodes();
            int preLen = preList.getLength();
            int preCount = 0;
            String prefilename = null;

            while (preCount < preLen) {
               Node preNode = preList.item(preCount);
               if (preNode.getNodeType() != 1) {
                  preCount++;
               } else {
                  if (preNode.getNodeName().equals("on")) {
                     Node classNode = preNode.getFirstChild();
                     if (classNode != null) {
                        this.xmlData.getDependencyContext().addElement(classNode.getNodeValue());
                     }
                  }

                  preCount++;
               }
            }
         } else if (nodeName.equals("preInstall")) {
            NodeList preList = node.getChildNodes();
            int preLen = preList.getLength();
            int preCount = 0;

            for (String prefilename = null; preCount < preLen; preCount++) {
               Node preNode = preList.item(preCount);
               prefilename = preNode.getNodeName();
               String className = null;
               Properties prop = null;
               ArrayList depenArrayList = null;
               ArrayList classPath = null;
               if (prefilename.equals("className")) {
                  className = ((Element)preNode).getAttribute("name");
                  NodeList subchildList = preNode.getChildNodes();
                  int len = subchildList.getLength();
                  int count = 0;
                  String versionChild = null;
                  prop = new Properties();

                  for (classPath = new ArrayList(); count < len; count++) {
                     Node subChildNodex = subchildList.item(count);
                     versionChild = subChildNodex.getNodeName();
                     if (versionChild.equals("property")) {
                        String propertyNamex = null;
                        String propertyValuex = null;
                        propertyNamex = ((Element)subChildNodex).getAttribute("name");
                        propertyValuex = ((Element)subChildNodex).getAttribute("value");
                        if (propertyNamex != null && propertyValuex != null) {
                           prop.setProperty(propertyNamex, propertyValuex);
                        }
                     } else if (versionChild.equals("classPath")) {
                        classPath.add(subChildNodex.getFirstChild().getNodeValue());
                     } else if (versionChild.equals("dependentClasses")) {
                        NodeList depenList = subChildNodex.getChildNodes();
                        int depenLen = depenList.getLength();
                        int depenCount = 0;

                        for (depenArrayList = new ArrayList(); depenCount < depenLen; depenCount++) {
                           Node depenNode = depenList.item(depenCount);
                           String depenFileName = depenNode.getNodeName();
                           String depenClassName = null;
                           if (depenFileName.equals("dependentClassName")) {
                              depenClassName = ((Element)depenNode).getAttribute("name");
                              depenArrayList.add(depenClassName);
                           }
                        }
                     }
                  }

                  Object[] obj = this.xmlData.getPreInstallClasses();
                  int leng = obj.length;

                  for (int j = leng; j < leng + 4; j += 4) {
                     Object[] tmp = new Object[j + 4];
                     System.arraycopy(obj, 0, tmp, 0, j);
                     tmp[j] = className;
                     tmp[j + 1] = depenArrayList;
                     tmp[j + 2] = classPath;
                     tmp[j + 3] = prop;
                     obj = tmp;
                  }

                  this.xmlData.setPreInstallClasses(obj);
               }
            }
         } else if (nodeName.equals("postInstall")) {
            NodeList preList = node.getChildNodes();
            int preLen = preList.getLength();
            int preCount = 0;

            for (String prefilenamex = null; preCount < preLen; preCount++) {
               Node preNode = preList.item(preCount);
               prefilenamex = preNode.getNodeName();
               String className = null;
               Properties prop = null;
               ArrayList depenArrayList = null;
               ArrayList classPath = null;
               if (prefilenamex.equals("className")) {
                  className = ((Element)preNode).getAttribute("name");
                  NodeList subchildList = preNode.getChildNodes();
                  int len = subchildList.getLength();
                  int count = 0;
                  String versionChild = null;
                  prop = new Properties();

                  for (classPath = new ArrayList(); count < len; count++) {
                     Node subChildNodex = subchildList.item(count);
                     versionChild = subChildNodex.getNodeName();
                     if (versionChild.equals("property")) {
                        String propertyNamex = null;
                        String propertyValuex = null;
                        propertyNamex = ((Element)subChildNodex).getAttribute("name");
                        propertyValuex = ((Element)subChildNodex).getAttribute("value");
                        if (propertyNamex != null && propertyValuex != null) {
                           prop.setProperty(propertyNamex, propertyValuex);
                        }
                     } else if (versionChild.equals("classPath")) {
                        classPath.add(subChildNodex.getFirstChild().getNodeValue());
                     } else if (versionChild.equals("dependentClasses")) {
                        NodeList depenList = subChildNodex.getChildNodes();
                        int depenLen = depenList.getLength();
                        int depenCount = 0;

                        for (depenArrayList = new ArrayList(); depenCount < depenLen; depenCount++) {
                           Node depenNode = depenList.item(depenCount);
                           String depenFileName = depenNode.getNodeName();
                           String depenClassName = null;
                           if (depenFileName.equals("dependentClassName")) {
                              depenClassName = ((Element)depenNode).getAttribute("name");
                              depenArrayList.add(depenClassName);
                           }
                        }
                     }
                  }

                  Object[] obj = this.xmlData.getPostInstallClasses();
                  int leng = obj.length;

                  for (int j = leng; j < leng + 4; j += 4) {
                     Object[] tmp = new Object[j + 4];
                     System.arraycopy(obj, 0, tmp, 0, j);
                     tmp[j] = className;
                     tmp[j + 1] = depenArrayList;
                     tmp[j + 2] = classPath;
                     tmp[j + 3] = prop;
                     obj = tmp;
                  }

                  this.xmlData.setPostInstallClasses(obj);
               }
            }
         } else if (nodeName.equals("add")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }
         } else if (nodeName.equals("fileGroup")) {
            FileGroup group = new FileGroup();
            group.setCondition(node.getAttributes());
            this.xmlData.getFileGroups().addElement(group);
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }

            if (!this.isInvokedFromPatchCreation) {
               FileGroup filteredGroup = group.filterBasedOnConditionAndGet();
               if (filteredGroup.getJarNameVector().isEmpty() && filteredGroup.getFileNameVector().isEmpty() && filteredGroup.getDeletedFiles().isEmpty()) {
                  this.xmlData.getFileGroups().remove(group);
               }
            } else {
               this.xmlData.addConditionalGroup(group);
            }
         } else if (nodeName.equals("newFiles")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }
         } else if (nodeName.equals("zipFiles")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();

            for (int ctr = 0; ctr < childListLen; ctr++) {
               Node childNode = childList.item(ctr);
               this.processNodeDetails(childNode);
            }
         } else if (nodeName.equals("version")) {
            NewFileGroup newFiles = new NewFileGroup();
            newFiles.setVersionName(((Element)node).getAttribute("name"));
            this.xmlData.setNewFileGroup(newFiles);
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("fileName")) {
                     filename = childNode.getFirstChild().getNodeValue();
                     newFiles.getFilesList().add(filename);
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("archive")) {
            ZipFileGroup zipFiles = new ZipFileGroup();
            zipFiles.setZipName(((Element)node).getAttribute("name"));
            this.xmlData.setZipFileGroup(zipFiles);
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("fileName")) {
                     filename = childNode.getFirstChild().getNodeValue();
                     zipFiles.getFilesList().add(filename);
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("targetToUpdate")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("jarName")) {
                     filename = childNode.getFirstChild().getNodeValue();
                     FileGroup fileGrpObj = (FileGroup)this.xmlData.getFileGroups().lastElement();
                     fileGrpObj.getJarNameVector().addElement(filename);
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("filesToUpdate")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("fileName")) {
                     filename = childNode.getFirstChild().getNodeValue();
                     FileGroup fileGrpObj = (FileGroup)this.xmlData.getFileGroups().lastElement();
                     fileGrpObj.getFileNameVector().addElement(filename);
                     Node tempWritableAttribute = childNode.getAttributes().getNamedItem("tempWrite");
                     if (tempWritableAttribute != null) {
                        String tempWritableBool = tempWritableAttribute.getNodeValue();
                        tempWritableBool = tempWritableBool != null && tempWritableBool.equalsIgnoreCase("true") ? "true" : "false";
                        if (Boolean.parseBoolean(tempWritableBool)) {
                           fileGrpObj.addTempWritableFiles(filename);
                        }
                     }
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("filesToDelete")) {
            NodeList childList = node.getChildNodes();
            int childListLen = childList.getLength();
            int ctr = 0;
            String filename = null;

            while (ctr < childListLen) {
               Node childNode = childList.item(ctr);
               if (childNode.getNodeType() != 1) {
                  ctr++;
               } else {
                  if (childNode.getNodeName().equals("fileName")) {
                     filename = childNode.getFirstChild().getNodeValue();
                     FileGroup fileGrpObj = (FileGroup)this.xmlData.getFileGroups().lastElement();
                     fileGrpObj.addDeletedFileEntry(filename);
                  } else {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  }

                  ctr++;
               }
            }
         } else if (nodeName.equals("delete")) {
            NodeList childNodes = node.getChildNodes();
            int nodesCount = childNodes.getLength();

            for (int cnt = 0; cnt < nodesCount; cnt++) {
               Node childNode = childNodes.item(cnt);
               if (childNode.getNodeType() == 1) {
                  if (childNode.getNodeName().equals("fileName")) {
                     String fileName = childNode.getFirstChild().getNodeValue();
                     this.updateData.markFileForDelete(fileName);
                  } else if (!childNode.getNodeName().equals("jarEntries")) {
                     System.out.println("INVALID NODE:" + childNode.getNodeName());
                  } else {
                     String jarName = ((Element)childNode).getAttribute("jarName");
                     Set<String> deletedJarEntries = new TreeSet<>();
                     NodeList subChildNodes = childNode.getChildNodes();

                     for (int l = 0; l < subChildNodes.getLength(); l++) {
                        Node subChildNodex = subChildNodes.item(l);
                        if (subChildNodex.getNodeType() == 1 && subChildNodex.getNodeName().equals("jarEntry")) {
                           String jarEntry = subChildNodex.getFirstChild().getNodeValue();
                           deletedJarEntries.add(jarEntry);
                        }
                     }

                     this.updateData.markJarEntriesForDelete(jarName, deletedJarEntries);
                  }
               }
            }
         } else if (nodeName.equals("Properties")) {
            NodeList subchildList = node.getChildNodes();
            int len = subchildList.getLength();
            int count = 0;
            String childNode = null;

            Properties prop;
            for (prop = new Properties(); count < len; count++) {
               Node subChildNodex = subchildList.item(count);
               childNode = subChildNodex.getNodeName();
               String propertyNamex = null;
               String propertyValuex = null;
               if (childNode.equals("property")) {
                  propertyNamex = ((Element)subChildNodex).getAttribute("name");
                  propertyValuex = ((Element)subChildNodex).getAttribute("value");
               }

               if (propertyNamex != null && propertyValuex != null) {
                  prop.setProperty(propertyNamex, propertyValuex);
               }
            }

            this.xmlData.setGeneralProps(prop);
         }
      }
   }

   private boolean isInRange(String lowerVersion, String higherVersion) {
      try {
         String[] higherArray = higherVersion.split("\\.");
         String[] lowerArray = lowerVersion.split("\\.");
         if (higherArray.length >= lowerArray.length) {
            if (lowerVersion.equals(higherVersion)) {
               return false;
            }

            int value1 = Integer.parseInt(higherArray[0]);
            int value2 = Integer.parseInt(lowerArray[0]);
            if (value1 < value2) {
               return false;
            }

            if (value1 == value2) {
               for (int i = 1; i < lowerArray.length; i++) {
                  if (Integer.parseInt(higherArray[i]) < Integer.parseInt(lowerArray[i])) {
                     return false;
                  }

                  if (Integer.parseInt(higherArray[i]) > Integer.parseInt(lowerArray[i])) {
                     return true;
                  }
               }
            }
         } else if (higherArray.length < lowerArray.length) {
            return false;
         }

         return true;
      } catch (Exception var8) {
         LOGGER.log(Level.WARNING, "Some exception occurred while validating if versions are in range.", (Throwable)var8);
         return false;
      }
   }

   private void processReadMe(Node fileNode, Map<String, ReadMeHandler> versionVsReadMe) {
      NamedNodeMap attributes = fileNode.getAttributes();
      String range = this.getRange(attributes);
      String location = attributes.getNamedItem("location").getNodeValue();
      String opensWith = attributes.getNamedItem("opensWith") != null ? attributes.getNamedItem("opensWith").getNodeValue() : null;
      boolean isDefaultPresent = attributes.getNamedItem("default") != null;
      if (isDefaultPresent) {
         if (!versionVsReadMe.containsKey("default")) {
            this.validateReadMe(attributes, false);
            ReadMeHandler read = new DefaultReadMeHandler();
            read.setReadme(location, opensWith);
            versionVsReadMe.put("default", read);
         } else {
            throw new IllegalArgumentException("Cannot have more than one readme default tag.");
         }
      } else {
         this.validateReadMe(attributes, true);
         ReadMeHandler read = (ReadMeHandler)(!versionVsReadMe.containsKey(range) ? new DefaultReadMeHandler() : versionVsReadMe.get(range));
         read.setReadme(location, opensWith, this.getCriteria(attributes));
         versionVsReadMe.put(range, read);
      }
   }

   private void validateReadMe(NamedNodeMap attributes, boolean checkCriteria) {
      Node from = attributes.getNamedItem("from");
      Node to = attributes.getNamedItem("to");
      if (checkCriteria) {
         if (from == null && to != null) {
            throw new IllegalArgumentException("To attribute cannot be present without from attribute in readme tag.");
         }

         if (attributes.getNamedItem("language") == null && attributes.getNamedItem("edition") == null && attributes.getNamedItem("from") == null) {
            throw new IllegalArgumentException("Atleast one attribute from language/edition/from should be present in readme tag which is not default");
         }
      }

      this.validateIsEmpty(attributes, "location", "language", "from", "to", "edition");
      if (from != null && to != null) {
         if (!this.isInRange(from.getNodeValue(), this.xmlData.getProductVersion()) || !this.isInRange(to.getNodeValue(), this.xmlData.getProductVersion())) {
            throw new IllegalArgumentException("From/to version should not be greater than or equal to product version :: " + this.xmlData.getProductVersion());
         }

         if (!this.isInRange(from.getNodeValue(), to.getNodeValue())) {
            throw new IllegalArgumentException(
               "Version specified in from and to version :: [from : "
                  + from.getNodeValue()
                  + "  "
                  + "to :: "
                  + to.getNodeValue()
                  + "] are not in range for readme location :: "
                  + attributes.getNamedItem("location").getNodeValue()
            );
         }
      }
   }

   private void validateIsEmpty(NamedNodeMap attributeMap, String... attributes) {
      for (String attribute : attributes) {
         if (attributeMap.getNamedItem(attribute) != null && attributeMap.getNamedItem(attribute).getNodeValue().trim().isEmpty()) {
            throw new IllegalArgumentException("The attribute " + attribute + " should not be empty for readmeFiles/readme tag.");
         }

         if (attribute.equals("location") && attributeMap.getNamedItem("location").getNodeValue().startsWith("file://")) {
            throw new IllegalArgumentException("The location should not start with 'file://' for readmeFiles/readme tag.");
         }
      }
   }

   private String getRange(NamedNodeMap attributes) {
      String range = "";
      Node from = attributes.getNamedItem("from");
      Node to = attributes.getNamedItem("to");
      if (from != null) {
         range = from.getNodeValue();
      }

      if (to != null) {
         range = range.concat("-").concat(to.getNodeValue());
      }

      return range.isEmpty() ? this.xmlData.getProductVersion() : range;
   }

   private String[] getCriteria(NamedNodeMap attributes) {
      List<String> criteriaList = new ArrayList<>();
      String[] criteriaAttributes = new String[]{"language", "edition"};

      for (String criteria : criteriaAttributes) {
         if (attributes.getNamedItem(criteria) != null) {
            criteriaList.add(criteria.concat(":").concat(attributes.getNamedItem(criteria).getNodeValue()));
         } else {
            criteriaList.add(criteria.concat(":").concat(criteria.equals("language") ? "all" : ""));
         }
      }

      return criteriaList.toArray(new String[0]);
   }

   public XmlData getXmlData() {
      return this.xmlData;
   }

   private ArrayList getFeatureCompatibility(Node childNode) {
      NodeList list = childNode.getChildNodes();
      int listLen = list.getLength();
      int length = 0;
      String subfilename = null;
      ArrayList fList = new ArrayList();

      while (length < listLen) {
         Node subChild = list.item(length);
         if (subChild.getNodeType() != 1) {
            length++;
         } else {
            subfilename = subChild.getNodeName();
            if (!subfilename.equals("compProductName")) {
               break;
            }

            FeatureCompInfo fcomp = new FeatureCompInfo();
            String productNameKey = ((Element)subChild).getAttribute("name");
            NodeList subchildList = subChild.getChildNodes();
            int len = subchildList.getLength();
            int count = 0;
            String versionChild = null;
            fcomp.setProductName(productNameKey);
            fList.add(fcomp);

            label60:
            while (true) {
               if (count < len) {
                  Node subChildNode = subchildList.item(count);
                  if (subChildNode.getNodeType() != 1) {
                     count++;
                     continue;
                  }

                  versionChild = subChildNode.getNodeName();
                  String version = null;
                  if (versionChild.equals("version")) {
                     FeaturePrdVersionInfo fvcomp = new FeaturePrdVersionInfo();
                     version = ((Element)subChildNode).getAttribute("compProductVersion");
                     NodeList patchchildList = subChildNode.getChildNodes();
                     int plength = patchchildList.getLength();
                     int pcount = 0;
                     String patchChild = null;
                     fvcomp.setProductVersion(version);
                     fcomp.addPrdVersionInfo(fvcomp);
                     FeatureVersionComp fpComp = new FeatureVersionComp();

                     while (true) {
                        if (pcount < plength) {
                           Node child = patchchildList.item(pcount);
                           if (child.getNodeType() != 1) {
                              pcount++;
                              continue;
                           }

                           if (child.getNodeName().equals("compFPVersion") || child.getNodeName().equals("compPatchVersion")) {
                              if (child.getNodeName().equals("compFPVersion")) {
                                 String feature = ((Element)child).getAttribute("name");
                                 String featureOption = ((Element)child).getAttribute("option");
                                 String featureValue = child.getFirstChild().getNodeValue();
                                 fpComp.addVersion(feature, featureOption, featureValue);
                              }

                              if (child.getNodeName().equals("compPatchVersion")) {
                                 String option = ((Element)child).getAttribute("option");
                                 String value = child.getFirstChild().getNodeValue();
                                 fpComp.setCompPatchOption(option);
                                 fpComp.setCompPatchVersion(value);
                              }

                              pcount++;
                              continue;
                           }

                           System.out.println("INVALID NODE:" + child.getNodeName());
                        }

                        fvcomp.setFeatureVersionComp(fpComp);
                        count++;
                        continue label60;
                     }
                  }
               }

               length++;
               break;
            }
         }
      }

      return fList;
   }

   private void callTransformer(String inputXML) throws Exception {
      Document document = this.getDocument(inputXML);
      String readMeDTDPath = "conf" + File.separator + "readme.dtd";
      String parentPath = Paths.get(inputXML).toFile().getParentFile().getCanonicalPath();
      Path readMe = Paths.get(parentPath, "readme.dtd");
      if (Files.exists(readMe)) {
         try {
            readMeDTDPath = new URL("file:///" + readMe.toString()).toString();
         } catch (Exception var12) {
            LOGGER.log(
               Level.WARNING,
               "Some issue occurred while getting the url path for readme.dtd. {0} . Setting the readme.dtd url path as \"conf"
                  + File.separator
                  + "readme.dtd\"",
               var12.getMessage()
            );
            readMeDTDPath = "conf" + File.separator + "readme.dtd";
         }
      }

      TransformerFactory transformerfactory = TransformerFactory.newInstance();
      Transformer transformer = transformerfactory.newTransformer();
      DOMImplementation domImplementation = document.getImplementation();
      DocumentType docType = domImplementation.createDocumentType("docType", null, readMeDTDPath);
      transformer.setOutputProperty("doctype-system", docType.getSystemId());
      transformer.setOutputProperty("indent", "yes");
      transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
      DOMSource source = new DOMSource(document);
      StreamResult result = new StreamResult(inputXML);
      transformer.transform(source, result);
   }

   private Document getDocument(String fileName) {
      Document document = null;

      try {
         System.setProperty("javax.xml.transform.TransformerFactory", "com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl");
         System.setProperty("javax.xml.parsers.DocumentBuilderFactory", "com.sun.org.apache.xerces.internal.jaxp.DocumentBuilderFactoryImpl");
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         docBuilderFactory.setValidating(false);
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();

         try (FileInputStream fis = new FileInputStream(fileName)) {
            document = docBuilder.parse(fis);
         }
      } catch (Exception var18) {
         LOGGER.log(Level.WARNING, "Some issue occurred while creating the document for inputXML file", (Throwable)var18);
      }

      return document;
   }

   private boolean isReadMeError(String message) {
      return (message.contains("readme") || message.contains("readme-files")) && !message.contains("updation");
   }
}
