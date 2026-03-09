package com.adventnet.tools.update.viewer;

import com.adventnet.tools.update.util.Criteria;
import com.adventnet.tools.update.util.EnhancedFileFilter;
import com.adventnet.tools.update.util.GroupingFunction;
import com.adventnet.tools.update.util.JarFileUtil;
import com.adventnet.tools.update.util.ZipDiffUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.zip.ZipFile;

public class PatchQueryTool {
   private String productHome = ".";
   private String ppmFile = null;
   private ConfReader confReader = null;
   private ZipDiffUtil diffUtil = null;
   private InfQueryHelper infHelper = null;
   private HashMap baseIdVsFileList = new HashMap();
   private final String EXCEPTIONS = "ExceptionCases";
   private final String NEWFILES = "NewFiles";
   private final String REINTRODUCED = "ReIntroducedFiles";
   private final String MODIFIED = "ModifiedFiles";

   public static void main(String[] args) throws Exception {
      if (args.length != 2) {
         System.out.println("USAGE : java com.adventnet.tools.update.viewer.PatchQueryTool <ProductHome> <PPMFile>");
         System.exit(0);
      }

      List excludeCRCList = new Vector();
      excludeCRCList.add("*.class");
      Properties props = new Properties();
      props.put("ExcludeForCRC", excludeCRCList);
      PatchQueryTool pqt = new PatchQueryTool(args[0], args[1], props);
      pqt.getFileList("ExceptionCases");
      pqt.getFileList("ModifiedFiles");
      pqt.getFileList("NewFiles");
      pqt.getFileList("ReIntroducedFiles");
   }

   public PatchQueryTool(String productHome, String ppmFile, Properties props) throws Exception {
      this.productHome = productHome;
      this.ppmFile = ppmFile;
      this.parseTheXML(productHome);
      this.extractFiles();
      File bFile = new File(productHome);
      ZipFile pZip = new ZipFile(ppmFile);
      Properties propsForDiff = new Properties();
      propsForDiff.setProperty("ProductHome", productHome);
      propsForDiff.put("ExcludeForCRC", this.getFilterForAction("ExcludeForCRC"));
      propsForDiff.put("ExcludeForDiff", this.getFilterForAction("ExcludeForDiff"));
      this.diffUtil = new ZipDiffUtil(bFile, pZip, propsForDiff);
      pZip.close();
      this.infHelper = new InfQueryHelper(productHome);
   }

   private void parseTheXML(String productHome) throws Exception {
      File file = new File(productHome, "Patch/DiffViewer/conf/QueryPatch.xml");
      this.confReader = new ConfReader(file);
   }

   private void extractFiles() {
      Hashtable table = this.confReader.getFilesToExtract();
      Enumeration en = table.keys();

      while (en.hasMoreElements()) {
         String dirName = (String)en.nextElement();
         ArrayList list = (ArrayList)table.get(dirName);

         try {
            JarFileUtil.extractJarFile(this.ppmFile, list, new File(this.productHome, dirName));
         } catch (Exception var6) {
            System.err.println("Exception while extracting files from the list : " + list);
            var6.printStackTrace();
         }
      }
   }

   public String[] getBaseNodeIDs() {
      return this.confReader.getBaseNodeIDs();
   }

   public String getDisplayName(String baseID) {
      return this.confReader.getDisplayName(baseID);
   }

   public DocumentNodeProps[] getDocumentNodeProps() {
      return this.confReader.getDocumentNodeProps();
   }

   public Hashtable getFileList(String baseID) {
      EnhancedFileFilter fileFilter = this.confReader.getFileFilter(baseID);
      ArrayList tempList = null;
      if (baseID.equals("ExceptionCases")) {
         tempList = this.getExceptionFiles();
      } else if (baseID.equals("ModifiedFiles")) {
         tempList = this.getModifiedFiles();
      } else if (baseID.equals("ReIntroducedFiles")) {
         tempList = this.getReIntroducedFiles();
      } else {
         if (!baseID.equals("NewFiles")) {
            System.err.println("Unknown baseID [ " + baseID + " ] specified.");
            return null;
         }

         tempList = this.getNewFiles();
      }

      this.baseIdVsFileList.put(baseID, tempList.clone());
      tempList = this.removePlatformSpecificFiles(tempList);
      GroupingFunction gr = this.confReader.getGroupingFunction();
      return gr.groupElements(tempList);
   }

   private ArrayList getExceptionFiles() {
      if (this.baseIdVsFileList.get("ExceptionCases") != null) {
         return (ArrayList)this.baseIdVsFileList.get("ExceptionCases");
      } else {
         EnhancedFileFilter fileFilter = this.confReader.getFileFilter("ExceptionCases");
         ArrayList tempList = this.diffUtil.getModifiedFiles(fileFilter);
         return this.infHelper.filterFilesBasedOnContext(tempList);
      }
   }

   private ArrayList getModifiedFiles() {
      if (this.baseIdVsFileList.get("ModifiedFiles") != null) {
         return (ArrayList)this.baseIdVsFileList.get("ModifiedFiles");
      } else {
         EnhancedFileFilter fileFilter = this.confReader.getFileFilter("ModifiedFiles");
         ArrayList tempList = this.diffUtil.getModifiedFiles(fileFilter);
         tempList.addAll(this.infHelper.getModifiedJars());
         tempList = this.infHelper.filterFilesBasedOnContext(tempList);
         tempList.removeAll(this.getExceptionFiles());
         return tempList;
      }
   }

   private ArrayList getNewFiles() {
      if (this.baseIdVsFileList.get("NewFiles") != null) {
         return (ArrayList)this.baseIdVsFileList.get("NewFiles");
      } else {
         ArrayList tempList = this.infHelper.getNewFiles();
         EnhancedFileFilter fileFilter = this.confReader.getFileFilter("NewFiles");
         if (fileFilter != null) {
            ArrayList list = new ArrayList();
            int size = tempList.size();

            for (int i = 0; i < size; i++) {
               String fileName = (String)tempList.remove(0);
               if (fileFilter.accept(fileName)) {
                  list.add(fileName);
               }
            }

            tempList = list;
         }

         return tempList;
      }
   }

   private ArrayList getReIntroducedFiles() {
      if (this.baseIdVsFileList.get("ReIntroducedFiles") != null) {
         return (ArrayList)this.baseIdVsFileList.get("ReIntroducedFiles");
      } else {
         EnhancedFileFilter fileFilter = this.confReader.getFileFilter("ReIntroducedFiles");
         ArrayList tempList = this.diffUtil.getNewFiles(fileFilter);
         tempList = this.infHelper.filterFilesBasedOnContext(tempList);
         tempList.removeAll(this.getNewFiles());
         tempList.removeAll(this.getModifiedFiles());
         return tempList;
      }
   }

   private EnhancedFileFilter getFilterForAction(String action) {
      EnhancedFileFilter filter = new EnhancedFileFilter();
      if (action.equals("ExcludeForCRC")) {
         Criteria crit = new Criteria();
         crit.addCriterion("*.class", "REJECT");
         filter.setCriteria(crit);
      } else if (action.equals("ExcludeForDiff")) {
         Criteria crit = new Criteria();
         crit.addCriterion("Patch/", "REJECT");
         crit.addCriterion("*.class", "REJECT");
         filter.setCriteria(crit);
      }

      return filter;
   }

   private ArrayList removePlatformSpecificFiles(ArrayList fileList) {
      EnhancedFileFilter filter = new EnhancedFileFilter();
      Criteria crit = new Criteria();
      String osName = System.getProperty("os.name").toLowerCase();
      if (osName.indexOf("windows") != -1) {
         crit.addCriterion("*.so", "REJECT");
         crit.addCriterion("*.sh", "REJECT");
      } else {
         crit.addCriterion("*.exe", "REJECT");
         crit.addCriterion("*.dll", "REJECT");
         crit.addCriterion("*.bat", "REJECT");
      }

      filter.setCriteria(crit);
      int size = fileList.size();
      ArrayList listToReturn = new ArrayList();

      for (int i = 0; i < size; i++) {
         String fName = (String)fileList.remove(0);
         if (filter.accept(fName)) {
            listToReturn.add(fName);
         }
      }

      return listToReturn;
   }

   private void log(String message) {
   }
}
