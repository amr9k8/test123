package com.adventnet.tools.update;

import com.adventnet.tools.update.installer.CustomPatchStateTracker;
import com.adventnet.tools.update.installer.CustomPatchValidator;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.Vector;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

public class XmlData {
   private String productName = null;
   private String productID = null;
   private String productVersion = null;
   private String patchVersion = null;
   private static final Logger LOGGER = Logger.getLogger(XmlData.class.getName());
   private HashMap jarCompatible = null;
   private String patchDescription = null;
   private String patchReadme = null;
   private String patchReadmeUrl = null;
   private Vector fileGroups = null;
   private Object[] preInstallClasses = null;
   private Object[] postInstallClasses = null;
   private Vector dependencyContext = null;
   private Hashtable contextTable = null;
   private Properties generalProps = null;
   private String displayName = null;
   private String featureName = null;
   private String patchType = null;
   private String patchContentType = null;
   private ArrayList featureComp = null;
   private ArrayList newFilesGroup = null;
   private ArrayList zipFilesGroup = null;
   private Node localeReadmeElement = null;
   private int readMeType = 1;
   private CustomPatchValidator cpv = null;
   private CustomPatchStateTracker cpst = null;
   private String resourceFile = null;
   private boolean autoClose = false;
   private long autoCloseDelay = 2000L;
   private Set<String> tempFilesSet = new HashSet<>();
   private String hotSwapHandlerClassName = null;
   private List<String> hotSwapHandlerdependentClassesList = null;
   private Map<String, Properties> cleanUpMap = new TreeMap<>();
   private Map<String, ReadMeHandler> versionVsReadMeFile = new HashMap<>();
   private Map<String, ReadMeHandler> readMeRangeLookUp = new HashMap<>();
   private List<FileGroup> conditionalGroup = new ArrayList<>();
   private String region = "GLOBAL";

   public XmlData() {
      this.fileGroups = new Vector();
      this.preInstallClasses = new Object[0];
      this.postInstallClasses = new Object[0];
      this.contextTable = new Hashtable();
      this.dependencyContext = new Vector();
      this.newFilesGroup = new ArrayList();
      this.zipFilesGroup = new ArrayList();
   }

   @Deprecated
   public void setLocaleSpecificReadme(Node localeElement) {
      this.localeReadmeElement = localeElement;
   }

   public void setPatchDescription(String desc) {
      this.patchDescription = desc;
   }

   public void setProductName(String name) {
      this.productName = name;
   }

   public void setProductVersion(String version) {
      this.productVersion = version;
   }

   public void setPatchVersion(String version) {
      this.patchVersion = version;
   }

   public void setJarCompatible(HashMap jar) {
      this.jarCompatible = jar;
   }

   @Deprecated
   public void setPatchReadme(String filename) {
      this.patchReadme = filename;
   }

   @Deprecated
   public void setPatchReadmeUrl(String readMeUrl) {
      this.patchReadmeUrl = readMeUrl;
   }

   @Deprecated
   public void setReadMeType(int patchReadMeType) {
      this.readMeType = patchReadMeType;
   }

   @Deprecated
   public int getReadMeType() {
      return this.readMeType;
   }

   @Deprecated
   public String getReadMe(int type) {
      return type == 3 ? this.patchReadmeUrl : this.patchReadme;
   }

   public String getProductID() {
      return this.productID;
   }

   public void setProductID(String productID) {
      productID = productID.startsWith("{") ? productID : "{".concat(productID);
      productID = productID.endsWith("}") ? productID : productID.concat("}");
      this.productID = productID;
   }

   public String getPatchDescription() {
      return this.patchDescription;
   }

   @Deprecated
   public String getPatchReadme() {
      return this.patchReadme;
   }

   @Deprecated
   public String getPatchReadmeUrl() {
      return this.patchReadmeUrl;
   }

   public Vector getFileGroups() {
      return this.fileGroups;
   }

   public ArrayList getNewFileGroup() {
      return this.newFilesGroup;
   }

   public void setNewFileGroup(NewFileGroup nfg) {
      this.newFilesGroup.add(nfg);
   }

   public ArrayList getZipFileGroup() {
      return this.zipFilesGroup;
   }

   public void setZipFileGroup(ZipFileGroup zfg) {
      this.zipFilesGroup.add(zfg);
   }

   public Object[] getPreInstallClasses() {
      return this.preInstallClasses;
   }

   public void setPreInstallClasses(Object[] obj) {
      this.preInstallClasses = obj;
   }

   public Object[] getPostInstallClasses() {
      return this.postInstallClasses;
   }

   public void setPostInstallClasses(Object[] obj) {
      this.postInstallClasses = obj;
   }

   public void setCustomPatchValidator(CustomPatchValidator cpv) {
      this.cpv = cpv;
   }

   public void setCustomPatchStateTracker(CustomPatchStateTracker cpst) {
      this.cpst = cpst;
   }

   /** @deprecated */
   public void setHotSwapListener(String hotSwapHandlerClassName) {
      this.hotSwapHandlerClassName = hotSwapHandlerClassName;
   }

   public void setHotSwapHandler(String hotSwapHandlerClassName) {
      this.hotSwapHandlerClassName = hotSwapHandlerClassName;
   }

   /** @deprecated */
   public void setHotSwapListenerDependents(List<String> hotSwapListenerdependentClassesList) {
      this.hotSwapHandlerdependentClassesList = hotSwapListenerdependentClassesList;
   }

   public void setHotSwapHandlerDependents(List<String> hotSwapHandlerdependentClassesList) {
      this.hotSwapHandlerdependentClassesList = hotSwapHandlerdependentClassesList;
   }

   public void setResourceFile(String resourceFile) {
      this.resourceFile = resourceFile;
   }

   public void setAutoCloseDelay(long autoCloseDelay) {
      this.autoCloseDelay = autoCloseDelay;
   }

   public void setAutoClose(boolean autoClose) {
      this.autoClose = autoClose;
   }

   public Vector getDependencyContext() {
      return this.dependencyContext;
   }

   public String getPatchVersion() {
      return this.patchVersion;
   }

   public String getProductVersion() {
      return this.productVersion;
   }

   public CustomPatchValidator getCustomPatchValidator() {
      return this.cpv;
   }

   public CustomPatchStateTracker getCustomPatchStateTracker() {
      return this.cpst;
   }

   /** @deprecated */
   public String getHotSwapListener() {
      return this.hotSwapHandlerClassName;
   }

   /** @deprecated */
   public List<String> getHotSwapListenerDependents() {
      return this.hotSwapHandlerdependentClassesList;
   }

   public String getHotSwapHandler() {
      return this.hotSwapHandlerClassName;
   }

   public List<String> getHotSwapHandlerDependents() {
      return this.hotSwapHandlerdependentClassesList;
   }

   public String getResourceFile() {
      return this.resourceFile;
   }

   public boolean getAutoClose() {
      return this.autoClose;
   }

   public long getAutoCloseDelay() {
      return this.autoCloseDelay;
   }

   public HashMap getJarCompatible() {
      return this.jarCompatible;
   }

   public String getProductName() {
      return this.productName;
   }

   public Hashtable getContextTable() {
      return this.contextTable;
   }

   public void setDependencyContext(Vector v) {
      this.dependencyContext = v;
   }

   public void setContextTable(Hashtable table) {
      this.contextTable = table;
   }

   public Set<String> getTempFilesSet() {
      return Collections.unmodifiableSet(this.tempFilesSet);
   }

   public Document createDocument() {
      Document xmlDoc = null;

      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         DocumentBuilder builder = factory.newDocumentBuilder();
         xmlDoc = builder.newDocument();
         Element root = xmlDoc.createElement("xmlData");
         Element glob = xmlDoc.createElement("patchDetails");
         Element parse = this.createTextNode(xmlDoc, "patchDescription", this.patchDescription);
         Element prdID = this.createTextNode(xmlDoc, "productID", this.productID);
         Element name = this.createTextNode(xmlDoc, "productName", this.productName);
         Element version = this.createTextNode(xmlDoc, "productVersion", this.productVersion);
         Element disName = this.createTextNode(xmlDoc, "displayName", this.displayName);
         Element pType = this.createTextNode(xmlDoc, "patchType", this.patchType);
         Element feaType = this.createTextNode(xmlDoc, "feature", this.featureName);
         Element pCType = this.createTextNode(xmlDoc, "patchContentType", this.patchContentType);
         Element regionElement = this.createTextNode(xmlDoc, "region", this.region);
         Element patchVer = this.createTextNode(xmlDoc, "patchVersion", this.patchVersion);
         Element patchRea = null;
         if (this.patchReadmeUrl != null) {
            patchRea = this.createTextNode(xmlDoc, "patchReadmeUrl", this.patchReadmeUrl);
         } else {
            patchRea = this.createTextNode(xmlDoc, "patchReadme", this.patchReadme);
         }

         Element fc = this.createFeatureNode(xmlDoc, this.featureComp, "productCompatibility");
         Element jarComp = this.createJarNode(xmlDoc, this.jarCompatible, "jarCompatibility");
         Element update = this.createUpdateNode(xmlDoc, this.contextTable);
         Element props = this.createPropertiesNode(xmlDoc, this.generalProps);
         this.append(glob, name);
         this.append(glob, version);
         this.append(glob, regionElement);
         this.append(glob, prdID);
         this.append(glob, disName);
         this.append(glob, pType);
         this.append(glob, feaType);
         this.append(glob, pCType);
         this.append(glob, patchVer);
         this.append(glob, patchRea);
         this.append(glob, parse);
         if (this.readMeType == 2) {
            this.append(glob, this.createTextNode(xmlDoc, "patchReadmeFileUrl", "true"));
         }

         this.append(glob, fc);
         if (this.localeReadmeElement != null) {
            NodeList nl = this.localeReadmeElement.getChildNodes();
            Element lre = xmlDoc.createElement("LOCALEREADME");

            for (int li = 0; li < nl.getLength(); li++) {
               Node node = nl.item(li);
               if (node.getNodeType() == 1) {
                  Element cEle = xmlDoc.createElement(node.getNodeName());
                  Text textNod = xmlDoc.createTextNode(node.getFirstChild().getNodeValue());
                  cEle.appendChild(textNod);
                  lre.appendChild(cEle);
               }
            }

            this.append(glob, lre);
         }

         this.append(glob, this.createReadMe(xmlDoc));
         this.append(glob, jarComp);
         if (this.cpv != null) {
            this.append(glob, this.createCustomPatchValidator(xmlDoc, "customPatchValidator"));
         }

         if (this.cpst != null) {
            this.append(glob, this.createPatchStateTrackerElement(xmlDoc));
         }

         if (this.hotSwapHandlerClassName != null) {
            this.append(glob, this.createHotSwapHandlerElement(xmlDoc));
         }

         if (this.resourceFile != null) {
            this.append(glob, this.createTextNode(xmlDoc, "resourceFile", this.resourceFile));
         }

         if (this.autoClose) {
            this.append(glob, this.createTextNode(xmlDoc, "autoCloseOnSuccess", "true"));
            if (this.autoCloseDelay > 0L) {
               this.append(glob, this.createTextNode(xmlDoc, "autoCloseDelay", String.valueOf(this.autoCloseDelay)));
            }
         }

         this.append(root, glob);
         this.append(root, update);
         this.append(root, props);
         this.append(root, this.createCleanUpFiles(xmlDoc));
         xmlDoc.appendChild(root);
         return xmlDoc;
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
         throw new IllegalArgumentException("Cannot create inf.xml file due to issue ::" + var27.getMessage());
      }
   }

   public Map<String, Properties> getCleanUpFiles() {
      return this.cleanUpMap;
   }

   public void setCleanUpFiles(Map<String, Properties> cleanUpMap) {
      this.cleanUpMap = cleanUpMap;
   }

   private void append(Element element, Element toAppend) {
      if (toAppend != null) {
         element.appendChild(toAppend);
      }
   }

   private Element createCustomPatchValidator(Document xmlDoc, String name) {
      Element patchValiEle = xmlDoc.createElement(name);
      patchValiEle.setAttribute("name", this.cpv.getCustomPatchValidatorNode().getAttributes().getNamedItem("name").getNodeValue());

      for (String dependentJar : this.cpv.getDependentClassesList()) {
         Element depenClassPathElem = this.createTextNode(xmlDoc, "dependentClassPath", dependentJar);
         patchValiEle.appendChild(depenClassPathElem);
      }

      for (String classPathJar : this.cpv.getClassPathList()) {
         Element classPathElement = this.createTextNode(xmlDoc, "classPath", classPathJar);
         patchValiEle.appendChild(classPathElement);
      }

      Properties prop = this.cpv.getProperties();
      if (prop != null && !prop.isEmpty()) {
         Enumeration en = prop.keys();

         while (en.hasMoreElements()) {
            String key = (String)en.nextElement();
            String value = prop.getProperty(key);
            Element propElement = xmlDoc.createElement("property");
            propElement.setAttribute("name", key);
            propElement.setAttribute("value", prop.getProperty(key));
            patchValiEle.appendChild(propElement);
         }
      }

      return patchValiEle;
   }

   private Element createReadMe(Document xmlDoc) {
      if (this.versionVsReadMeFile != null && !this.versionVsReadMeFile.isEmpty()) {
         Element readMeFiles = xmlDoc.createElement("readme-files");

         for (Entry<String, ReadMeHandler> entry : this.versionVsReadMeFile.entrySet()) {
            ReadMeHandler readMeFactory = entry.getValue();
            String version = entry.getKey();
            Map<ReadMe, Properties> readmeVsCriteria = readMeFactory.getReadMeVsCriteria();

            for (Entry<ReadMe, Properties> entries : readmeVsCriteria.entrySet()) {
               Element readme = xmlDoc.createElement("readme");
               if (!version.equals(this.productVersion) && !version.equals("default")) {
                  String[] versionArray = version.split("-");
                  readme.setAttribute("from", versionArray[0]);
                  if (versionArray.length > 1 && versionArray[1] != null) {
                     readme.setAttribute("to", versionArray[1]);
                  }
               }

               ReadMe readMeFile = entries.getKey();
               Properties props = entries.getValue();
               if (version.equals("default")) {
                  readme = this.setLocation(readme, readMeFile.getReadmeFile(), readMeFile.getOpensWith());
                  readme.setAttribute("default", "true");
               } else {
                  readme = this.setLocation(readme, readMeFile.getReadmeFile(), readMeFile.getOpensWith());
                  readme = this.setCriteria(readme, props);
               }

               readMeFiles.appendChild(readme);
            }
         }

         return readMeFiles;
      } else {
         return null;
      }
   }

   private Element setLocation(Element readme, String... locationOpensWith) {
      if (locationOpensWith[1] != null) {
         readme.setAttribute("opensWith", locationOpensWith[1]);
      }

      readme.setAttribute("location", locationOpensWith[0]);
      return readme;
   }

   private Element setCriteria(Element readMeFiles, Properties criteriaValue) {
      if (criteriaValue != null && !criteriaValue.isEmpty()) {
         for (Entry<Object, Object> criteriaSet : criteriaValue.entrySet()) {
            readMeFiles.setAttribute(criteriaSet.getKey().toString(), criteriaSet.getValue().toString());
         }
      }

      return readMeFiles;
   }

   private Element createCleanUpFiles(Document xmlDoc) {
      Element tempFileCleanUp = xmlDoc.createElement("CleanUp");

      for (Entry<String, Properties> entries : this.cleanUpMap.entrySet()) {
         Properties props = entries.getValue();
         boolean isRegex = Boolean.parseBoolean(props.getProperty("isRegex"));
         Element child = !isRegex ? xmlDoc.createElement("file") : xmlDoc.createElement("regex");
         child.setAttribute("path", entries.getKey());
         child.setAttribute("setWritable", props.getProperty("setWritable"));
         tempFileCleanUp.appendChild(child);
      }

      return tempFileCleanUp;
   }

   private Element createPatchStateTrackerElement(Document xmlDoc) {
      Element trackerElement = xmlDoc.createElement("patchStateTracker");
      trackerElement.setAttribute("name", this.cpst.getTrackerImplementationClassName());

      for (String dependentClass : this.cpst.getDependentClassesList()) {
         Element depenClassPathElem = this.createTextNode(xmlDoc, "dependentClassPath", dependentClass);
         trackerElement.appendChild(depenClassPathElem);
      }

      Properties prop = this.cpst.getProperties();
      if (prop != null && !prop.isEmpty()) {
         Enumeration en = prop.keys();

         while (en.hasMoreElements()) {
            String key = (String)en.nextElement();
            String value = prop.getProperty(key);
            Element propElement = xmlDoc.createElement("property");
            propElement.setAttribute("name", key);
            propElement.setAttribute("value", value);
            trackerElement.appendChild(propElement);
         }
      }

      return trackerElement;
   }

   private Element createHotSwapHandlerElement(Document xmlDoc) {
      Element listenerElement = xmlDoc.createElement("hotSwapHandler");
      listenerElement.setAttribute("name", this.hotSwapHandlerClassName);
      if (this.hotSwapHandlerdependentClassesList != null) {
         for (String dependentClass : this.hotSwapHandlerdependentClassesList) {
            Element depenClassPathElem = this.createTextNode(xmlDoc, "dependentClassPath", dependentClass);
            listenerElement.appendChild(depenClassPathElem);
         }
      }

      return listenerElement;
   }

   private Element createTextNode(Document xmlDoc, String name, String key) {
      Element parse = null;
      if (key != null) {
         parse = xmlDoc.createElement(name);
         Text parseText = xmlDoc.createTextNode(key);
         parse.appendChild(parseText);
      }

      return parse;
   }

   private Element createNode(Document xmlDoc, HashMap hash, String name) {
      Element pcv = xmlDoc.createElement(name);
      if (hash != null) {
         ArrayList versionList = this.getVersions(hash);
         ArrayList products = this.getProducts(hash);

         for (int i = 0; i < products.size(); i++) {
            Element pcvChild = xmlDoc.createElement("compProductName");
            String productName = (String)products.get(i);
            pcvChild.setAttribute("name", productName);

            for (int j = 0; j < versionList.size(); j++) {
               String ver = (String)versionList.get(j);
               String key = productName + ":" + ver;
               if (hash.containsKey(key)) {
                  HashMap list = (HashMap)hash.get(key);
                  Element pcvVersion = xmlDoc.createElement("version");
                  pcvVersion.setAttribute("compProductVersion", ver);
                  pcvChild.appendChild(pcvVersion);
                  Set enum1 = list.keySet();

                  for (Object pcVer : enum1.toArray()) {
                     Object option = list.get(pcVer);
                     Element pcVersion = xmlDoc.createElement("compPatchVersion");
                     pcVersion.setAttribute("option", (String)option);
                     Text pcvText = xmlDoc.createTextNode((String)pcVer);
                     pcVersion.appendChild(pcvText);
                     pcvVersion.appendChild(pcVersion);
                  }
               }
            }

            pcv.appendChild(pcvChild);
         }
      }

      return pcv;
   }

   public ArrayList getProducts(HashMap hash) {
      Set enum1 = hash.keySet();
      Object[] obj = enum1.toArray();
      int count = obj.length;
      ArrayList versionList = new ArrayList();

      for (int i = 0; i < count; i++) {
         String pcvproduct = (String)obj[i];
         int index = pcvproduct.indexOf(":");
         String productName = pcvproduct.substring(0, index);
         if (!versionList.contains(productName)) {
            versionList.add(productName);
         }
      }

      return versionList;
   }

   public ArrayList getVersions(HashMap hash) {
      Set enum1 = hash.keySet();
      Object[] obj = enum1.toArray();
      int count = obj.length;
      ArrayList versionList = new ArrayList();

      for (int i = 0; i < count; i++) {
         String pcvproduct = (String)obj[i];
         int index = pcvproduct.indexOf(":");
         String version = pcvproduct.substring(pcvproduct.lastIndexOf(":") + 1);
         versionList.add(version);
      }

      return versionList;
   }

   private Element createUpdateNode(Document xmlDoc, Hashtable hash) {
      FileGroup fGroup = null;
      Element mainContext = xmlDoc.createElement("context");
      Object[] keyArray = hash.keySet().toArray();
      int arrayLength = keyArray.length;

      for (int l = arrayLength; l > 0; l--) {
         String contextName = null;
         contextName = (String)keyArray[l - 1];
         UpdateData context = (UpdateData)hash.get(contextName);
         String contextReadme = null;
         contextReadme = context.getContextReadme();
         String contextType = context.getContextType();
         String contextDesc = context.getContextDescription();
         Element updation = xmlDoc.createElement("updation");
         updation.setAttribute("context", contextName);
         updation.setAttribute("readme", contextReadme);
         updation.setAttribute("type", contextType);
         updation.setAttribute("details", contextDesc);
         Element dependent = this.createDependencyNode(xmlDoc, context.getDependencyVector());
         updation.appendChild(dependent);
         if (context.getEula() != null && !context.getEula().isEmpty()) {
            updation.appendChild(this.createEula(xmlDoc, context.getEula()));
         }

         Element elem = this.createPrePostNode(xmlDoc, context.getPreInstallArray(), "preInstall");
         updation.appendChild(elem);
         Element addElem = xmlDoc.createElement("add");
         List<String> modifiedJarNames = new ArrayList<>();
         Vector conVec = context.getContextVector();
         int vecSize = conVec.size();

         for (int i = 0; i < vecSize; i++) {
            fGroup = (FileGroup)conVec.elementAt(i);
            String jarName = null;
            int j = 0;
            if (j < fGroup.getJarNameVector().size()) {
               jarName = (String)fGroup.getJarNameVector().elementAt(j);
            }

            if (jarName != null) {
               Element fgElem = xmlDoc.createElement("fileGroup");
               ConditionalFileGroup group = fGroup.getCondition();
               if (group != null) {
                  group.convertToXmlElement(fgElem);
                  this.conditionalGroup.add(fGroup);
               }

               Element ttuElem = xmlDoc.createElement("targetToUpdate");
               Element jarElem = this.createTextNode(xmlDoc, "jarName", jarName);
               ttuElem.appendChild(jarElem);
               fgElem.appendChild(ttuElem);
               Element ftuElem = xmlDoc.createElement("filesToUpdate");

               for (int k = 0; k < fGroup.getFileNameVector().size(); k++) {
                  String fileName = (String)fGroup.getFileNameVector().elementAt(k);
                  Element fileElem = this.createTextNode(xmlDoc, "fileName", fileName);
                  ftuElem.appendChild(fileElem);
               }

               fgElem.appendChild(ftuElem);
               if (context.getJarEntriesMarkedForDelete(jarName) != null) {
                  Element delElem = xmlDoc.createElement("filesToDelete");

                  for (String entry : context.getJarEntriesMarkedForDelete(jarName)) {
                     Element fileElem = this.createTextNode(xmlDoc, "fileName", entry);
                     delElem.appendChild(fileElem);
                  }

                  fgElem.appendChild(delElem);
               }

               modifiedJarNames.add(jarName);
               addElem.appendChild(fgElem);
            }
         }

         for (int i = 0; i < vecSize; i++) {
            fGroup = (FileGroup)conVec.elementAt(i);
            String jarNamex = null;
            int jx = 0;
            if (jx < fGroup.getJarNameVector().size()) {
               jarNamex = (String)fGroup.getJarNameVector().elementAt(jx);
            }

            if (jarNamex == null) {
               Element fgElemx = xmlDoc.createElement("fileGroup");
               ConditionalFileGroup groupx = fGroup.getCondition();
               if (groupx != null) {
                  groupx.convertToXmlElement(fgElemx);
                  this.conditionalGroup.add(fGroup);
               } else {
                  this.removeFilesPresentIfExistsInConditionalGroup(fGroup);
               }

               Element ttuElem = xmlDoc.createElement("targetToUpdate");
               fgElemx.appendChild(ttuElem);
               List<String> tempWritableFiles = fGroup.getTempWritableFiles();
               Element ftuElem = xmlDoc.createElement("filesToUpdate");

               for (int k = 0; k < fGroup.getFileNameVector().size(); k++) {
                  String fileName = (String)fGroup.getFileNameVector().elementAt(k);
                  if (!this.tempFilesSet.contains(fileName)) {
                     Element fileElem = this.createTextNode(xmlDoc, "fileName", fileName);
                     if (tempWritableFiles.contains(fileName)) {
                        fileElem.setAttribute("tempWrite", "true");
                        this.tempFilesSet.add(fileName);
                     }

                     ftuElem.appendChild(fileElem);
                  }
               }

               fgElemx.appendChild(ftuElem);
               addElem.appendChild(fgElemx);
            }
         }

         ArrayList newList = context.getNewFileGroup();
         Element newElem = this.getNewFileElement(xmlDoc, newList);
         if (newElem != null) {
            addElem.appendChild(newElem);
         }

         updation.appendChild(addElem);
         ArrayList zipList = context.getZipFileGroup();
         Element zipElem = this.getZipFileElement(xmlDoc, zipList);
         if (zipElem != null) {
            addElem.appendChild(zipElem);
         }

         updation.appendChild(addElem);
         Set<String> deletedFiles = context.getFilesMarkedForDelete();
         Set<String> jarNamesContainingDeleteEntries = context.getJarNamesContainingDeleteEntries();
         if (!deletedFiles.isEmpty() || !jarNamesContainingDeleteEntries.isEmpty()) {
            Element deleteElem = xmlDoc.createElement("delete");

            for (String deletedFile : deletedFiles) {
               Element delFileElem = this.createTextNode(xmlDoc, "fileName", deletedFile);
               deleteElem.appendChild(delFileElem);
            }

            for (String jarNamexx : jarNamesContainingDeleteEntries) {
               if (!modifiedJarNames.contains(jarNamexx)) {
                  Element jarEntriesElem = xmlDoc.createElement("jarEntries");
                  jarEntriesElem.setAttribute("jarName", jarNamexx);

                  for (String deletedJarEntry : context.getJarEntriesMarkedForDelete(jarNamexx)) {
                     Element entryElem = this.createTextNode(xmlDoc, "jarEntry", deletedJarEntry);
                     jarEntriesElem.appendChild(entryElem);
                  }

                  deleteElem.appendChild(jarEntriesElem);
               }
            }

            updation.appendChild(deleteElem);
         }

         Element postElem = this.createPrePostNode(xmlDoc, context.getPostInstallArray(), "postInstall");
         updation.appendChild(postElem);
         mainContext.appendChild(updation);
      }

      return mainContext;
   }

   private Node createEula(Document xmlDoc, Map<String, String> eula) {
      Element eulaElement = xmlDoc.createElement("eula");

      for (Entry<String, String> eulaSet : eula.entrySet()) {
         String edition = eulaSet.getKey();
         String path = eulaSet.getValue();
         Element file = xmlDoc.createElement("file");
         file.setAttribute("path", path);
         file.setAttribute("edition", edition == null ? "default" : edition);
         eulaElement.appendChild(file);
      }

      return eulaElement;
   }

   private Element getNewFileElement(Document xmlDoc, ArrayList newList) {
      if (newList != null && !newList.isEmpty()) {
         Element newElem = xmlDoc.createElement("newFiles");
         int newSize = newList.size();

         for (int i = 0; i < newSize; i++) {
            NewFileGroup nfg = (NewFileGroup)newList.get(i);
            String versionName = nfg.getVersionName();
            Element verElem = xmlDoc.createElement("version");
            verElem.setAttribute("name", versionName);
            newElem.appendChild(verElem);
            ArrayList filesList = nfg.getFilesList();
            int len = filesList.size();

            for (int j = 0; j < len; j++) {
               String fileName = (String)filesList.get(j);
               Element fElem = this.createTextNode(xmlDoc, "fileName", fileName);
               verElem.appendChild(fElem);
            }
         }

         return newElem;
      } else {
         return null;
      }
   }

   private Element getZipFileElement(Document xmlDoc, ArrayList zipList) {
      if (zipList != null && !zipList.isEmpty()) {
         Element zipElem = xmlDoc.createElement("zipFiles");
         int zipSize = zipList.size();

         for (int i = 0; i < zipSize; i++) {
            ZipFileGroup zfg = (ZipFileGroup)zipList.get(i);
            String zipName = zfg.getZipName();
            Element archiveElem = xmlDoc.createElement("archive");
            archiveElem.setAttribute("name", zipName);
            ArrayList filesList = zfg.getFilesList();
            int len = filesList.size();

            for (int j = 0; j < len; j++) {
               String fileName = (String)filesList.get(j);
               Element fElem = this.createTextNode(xmlDoc, "fileName", fileName);
               archiveElem.appendChild(fElem);
               zipElem.appendChild(archiveElem);
            }
         }

         return zipElem;
      } else {
         return null;
      }
   }

   private Element createJarNode(Document xmlDoc, HashMap v, String s) {
      Element elem = xmlDoc.createElement(s);
      HashMap hash = v;
      if (v != null) {
         Set enum1 = v.keySet();

         for (Object key : enum1.toArray()) {
            Element pcvChild = xmlDoc.createElement("compJarName");
            pcvChild.setAttribute("name", (String)key);
            HashMap value = (HashMap)hash.get(key);
            Set valueSet = value.keySet();

            for (Object obKey : valueSet.toArray()) {
               Object obValue = value.get(obKey);
               Element pcvVersion = xmlDoc.createElement("property");
               pcvVersion.setAttribute("name", (String)obKey);
               pcvVersion.setAttribute("value", (String)obValue);
               pcvChild.appendChild(pcvVersion);
            }

            elem.appendChild(pcvChild);
         }
      }

      return elem;
   }

   private Element createDependencyNode(Document xmlDoc, Vector depenVec) {
      Element elem = xmlDoc.createElement("dependency");
      int size = depenVec.size();

      for (int i = 0; i < size; i++) {
         String conName = (String)depenVec.elementAt(i);
         Element conElem = this.createTextNode(xmlDoc, "on", conName);
         elem.appendChild(conElem);
      }

      return elem;
   }

   private Element createPrePostNode(Document xmlDoc, Object[] array, String s) {
      Element elem = xmlDoc.createElement(s);
      Object[] obj = array;
      int length = array.length;
      if (length != 0) {
         for (int j = 0; j < length; j += 4) {
            Object key = obj[j];
            Element pcvChild = xmlDoc.createElement("className");
            pcvChild.setAttribute("name", (String)key);
            Object depen = obj[j + 1];
            if (depen != null) {
               ArrayList depenList = (ArrayList)depen;
               int size = depenList.size();
               if (size == 0) {
                  break;
               }

               Element depenElem = xmlDoc.createElement("dependentClasses");

               for (int k = 0; k < size; k++) {
                  Element depenChild = xmlDoc.createElement("dependentClassName");
                  depenChild.setAttribute("name", (String)depenList.get(k));
                  depenElem.appendChild(depenChild);
               }

               pcvChild.appendChild(depenElem);
            }

            Object depenClassPath = obj[j + 2];
            if (depenClassPath != null) {
               ArrayList classPathList = (ArrayList)depenClassPath;
               int size = classPathList.size();

               for (int l = 0; l < size; l++) {
                  Element depenClassPathElem = this.createTextNode(xmlDoc, "classPath", (String)classPathList.get(l));
                  pcvChild.appendChild(depenClassPathElem);
               }
            }

            Properties value = (Properties)obj[j + 3];
            Enumeration e = value.keys();

            while (e.hasMoreElements()) {
               String obKey = (String)e.nextElement();
               String obValue = value.getProperty(obKey);
               Element pcvVersion = xmlDoc.createElement("property");
               pcvVersion.setAttribute("name", obKey);
               pcvVersion.setAttribute("value", obValue);
               pcvChild.appendChild(pcvVersion);
            }

            elem.appendChild(pcvChild);
         }
      }

      return elem;
   }

   public boolean updateXML(Document doc, String dir) {
      try {
         TransformerFactory transformerFactory = TransformerFactory.newInstance();
         Transformer transformer = transformerFactory.newTransformer();
         transformer.setOutputProperty("indent", "yes");
         transformer.setOutputProperty("omit-xml-declaration", "no");
         transformer.setOutputProperty("method", "xml");
         File outputFile = new File(dir);
         StreamResult result = new StreamResult(outputFile);
         DOMSource source = new DOMSource(doc);
         transformer.transform(source, result);
         return true;
      } catch (Exception var8) {
         System.out.println("Error in saving doc");
         var8.printStackTrace();
         return false;
      }
   }

   public void writeXmlFile(String dir) {
      this.updateXML(this.createDocument(), dir);
   }

   public void setGeneralProps(Properties prop) {
      this.generalProps = prop;
   }

   public Properties getGeneralProps() {
      return this.generalProps;
   }

   private Element createPropertiesNode(Document xmlDoc, Properties prop) {
      if (prop == null) {
         return null;
      } else {
         Element elem = xmlDoc.createElement("Properties");
         Enumeration e = prop.keys();

         while (e.hasMoreElements()) {
            String obKey = (String)e.nextElement();
            String obValue = prop.getProperty(obKey);
            Element property = xmlDoc.createElement("property");
            property.setAttribute("name", obKey);
            property.setAttribute("value", obValue);
            elem.appendChild(property);
         }

         return elem;
      }
   }

   public void setPatchDisplayName(String name) {
      this.displayName = name;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setFeatureName(String name) {
      this.featureName = name;
   }

   public String getFeatureName() {
      return this.featureName;
   }

   public void setPatchType(String type) {
      this.patchType = type;
   }

   public String getPatchType() {
      return this.patchType;
   }

   public void setPatchContentType(String type) {
      this.patchContentType = type;
   }

   public String getPatchContentType() {
      return this.patchContentType;
   }

   public void setFeatureCompatibility(ArrayList list) {
      this.featureComp = list;
   }

   public ArrayList getFeatureCompatibility() {
      return this.featureComp;
   }

   private Element createFeatureNode(Document xmlDoc, ArrayList list, String name) {
      Element fcv = xmlDoc.createElement(name);
      if (list != null && !list.isEmpty()) {
         int size = list.size();

         for (int i = 0; i < size; i++) {
            FeatureCompInfo fpc = (FeatureCompInfo)list.get(i);
            String productName = fpc.getProductName();
            Element prdElem = xmlDoc.createElement("compProductName");
            prdElem.setAttribute("name", productName);
            fcv.appendChild(prdElem);
            Object[] obj = fpc.getPrdVersionInfo();
            int s = obj.length;

            for (int j = 0; j < s; j++) {
               FeaturePrdVersionInfo fc = (FeaturePrdVersionInfo)obj[j];
               String productVersion = fc.getProductVersion();
               Element versionElem = xmlDoc.createElement("version");
               versionElem.setAttribute("compProductVersion", productVersion);
               prdElem.appendChild(versionElem);
               FeatureVersionComp fvc = fc.getFeatureVersionComp();
               if (fvc != null) {
                  String option = fvc.getCompPatchOption();
                  String compVers = fvc.getCompPatchVersion();
                  if (compVers != null && option != null) {
                     Element comPat = xmlDoc.createElement("compPatchVersion");
                     comPat.setAttribute("option", option);
                     versionElem.appendChild(comPat);
                     Text pcvText = xmlDoc.createTextNode(compVers);
                     comPat.appendChild(pcvText);
                     versionElem.appendChild(comPat);
                  }

                  String[] verr = fvc.getVersions();
                  if (verr != null) {
                     int len = verr.length;

                     for (int l = 0; l < verr.length; l += 3) {
                        String featureName = verr[l];
                        String featureOption = verr[l + 1];
                        String featureVersion = verr[l + 2];
                        Element fpvElem = xmlDoc.createElement("compFPVersion");
                        fpvElem.setAttribute("name", featureName);
                        fpvElem.setAttribute("option", featureOption);
                        Text pcvText = xmlDoc.createTextNode(featureVersion);
                        fpvElem.appendChild(pcvText);
                        versionElem.appendChild(fpvElem);
                     }
                  }
               }
            }
         }

         return fcv;
      } else {
         return fcv;
      }
   }

   @Deprecated
   public Node getLocaleSpecificReadme() {
      return this.localeReadmeElement;
   }

   public void setReadMe(Map<String, ReadMeHandler> versionVsReadMe) {
      for (Entry<String, ReadMeHandler> entries : versionVsReadMe.entrySet()) {
         String version = entries.getKey();
         this.versionVsReadMeFile.put(version, entries.getValue());
         if (version.contains("-")) {
            this.readMeRangeLookUp.put(version, entries.getValue());
         }
      }
   }

   public Map<String, ReadMeHandler> getReadMe() {
      return this.versionVsReadMeFile;
   }

   public String getReadMe(String pVersion, Path readmePath, String... criteriaAttributes) {
      String location = "";
      if (this.versionVsReadMeFile != null && !this.versionVsReadMeFile.isEmpty()) {
         String[] versions = new String[]{pVersion, this.productVersion, "default"};

         for (String version : versions) {
            ReadMeHandler readMe = this.getReadMeInRange(version);
            if (readMe != null) {
               String[] readMeFiles = this.getReadMe(readMe, version, criteriaAttributes);
               if (readMeFiles[0] == null) {
                  readMeFiles = this.getReadMe(this.getReadMeInRange("default"), "default", criteriaAttributes);
               }

               if (!readMeFiles[0].startsWith("http://") && !readMeFiles[0].startsWith("https://") && readmePath != null) {
                  if ((readMeFiles[1] == null || !readMeFiles[1].equals("app")) && readMeFiles[1] != null) {
                     return "file://" + Paths.get(readmePath.toString(), readMeFiles[0]).toString();
                  }

                  return Paths.get(readmePath.toString(), readMeFiles[0]).toString();
               }

               return readMeFiles[0];
            }
         }

         return location;
      } else {
         int type = this.getReadMeType();
         location = this.getReadMe(type);
         location = location == null ? "" : location;
         if (criteriaAttributes != null) {
            String language = criteriaAttributes[0].split(":")[1];
            if (language != null && language.length() == 2 && this.getLocaleSpecificReadme() != null) {
               NodeList lang = ((Element)this.getLocaleSpecificReadme()).getElementsByTagName(language);
               if (lang != null && lang.getLength() > 0) {
                  location = lang.item(0).getFirstChild().getNodeValue();
               }
            }
         }

         if (type == 3 || readmePath == null) {
            return location;
         } else {
            return type == 2 ? "file://" + Paths.get(readmePath.toString(), location).toString() : Paths.get(readmePath.toString(), location).toString();
         }
      }
   }

   private String[] getReadMe(ReadMeHandler readMe, String version, String[] criteriaAttributes) {
      return readMe.getReadme(version.equals("default") ? null : criteriaAttributes);
   }

   private ReadMeHandler getReadMeInRange(String productVersion) {
      for (String version : this.readMeRangeLookUp.keySet()) {
         String[] versionArray = version.split("-");
         String lowerVersion = versionArray[0];
         String higherVersion = versionArray[1];
         if (this.isInRange(lowerVersion, productVersion) && this.isInRange(productVersion, higherVersion)) {
            return this.readMeRangeLookUp.get(version);
         }
      }

      return this.versionVsReadMeFile.get(productVersion);
   }

   private boolean isInRange(String lowerVersion, String higherVersion) {
      try {
         String[] higherArray = higherVersion.split("\\.");
         String[] lowerArray = lowerVersion.split("\\.");
         if (higherArray.length >= lowerArray.length) {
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

   private FileGroup removeFilesPresentIfExistsInConditionalGroup(FileGroup fGroup) {
      if (fGroup != null) {
         Vector jar = fGroup.getJarNameVector();
         Vector file = fGroup.getFileNameVector();

         for (FileGroup group : this.conditionalGroup) {
            Vector conditionJar = group.getJarNameVector();
            Vector conditionFile = group.getFileNameVector();
            if (file != null && conditionFile != null) {
               for (int i = 0; i < file.size(); i++) {
                  Vector<String> stringVector = this.castToString(conditionFile);
                  if (stringVector.contains((String)file.elementAt(i))) {
                     fGroup.getFileNameVector().removeElementAt(i);
                  }
               }
            }
         }
      }

      return fGroup;
   }

   private Vector<String> castToString(Vector conditionFile) {
      Vector<String> castVector = new Vector<>();

      for (Object file : conditionFile) {
         castVector.addElement(file.toString());
      }

      return castVector;
   }

   public void addConditionalGroup(FileGroup group) {
      this.conditionalGroup.add(group);
   }

   public List<FileGroup> getConditionalGroups() {
      return Collections.unmodifiableList(this.conditionalGroup);
   }

   public void setRegion(String region) {
      this.region = region;
   }

   public String getRegion() {
      return this.region;
   }
}
