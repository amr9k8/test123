package com.adventnet.tools.update.viewer;

import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.NewFileGroup;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.XmlParser;
import com.adventnet.tools.update.installer.UpdateManager;
import com.adventnet.tools.update.util.Utils;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

public class InfQueryHelper {
   private String fileSep = System.getProperty("file.separator");
   private String productHome = null;
   private ArrayList fileNameList = new ArrayList();
   private ArrayList newFileList = new ArrayList();
   private ArrayList modifiedJars = new ArrayList();
   private String[] contextList = null;

   public InfQueryHelper(String productHome) {
      this.productHome = productHome;
      XmlParser xParser = new XmlParser(productHome + this.fileSep + "Patch" + this.fileSep + "inf.xml");
      XmlData xData = xParser.getXmlData();
      String currContext = UpdateManager.getSubProductName("conf");
      Hashtable contextTable = xData.getContextTable();
      ArrayList tempContext = new ArrayList();
      Enumeration en = contextTable.keys();

      while (en.hasMoreElements()) {
         tempContext.add((String)en.nextElement() + "/");
      }

      this.contextList = tempContext.toArray(new String[0]);
      UpdateData uData = (UpdateData)contextTable.get(currContext);
      if (uData != null) {
         Vector contextVector = uData.getContextVector();

         for (int i = 0; i < contextVector.size(); i++) {
            FileGroup fGroup = (FileGroup)contextVector.elementAt(i);
            if (fGroup.getJarNameVector().size() == 0) {
               this.fileNameList.addAll(fGroup.getFileNameVector());
            } else {
               this.modifiedJars.addAll(fGroup.getJarNameVector());
            }
         }

         String[] patchVersions = UpdateManager.getAllServicePackVersions(productHome);
         if (patchVersions == null) {
            patchVersions = new String[]{"BaseVersion"};
         } else {
            String[] tempVersions = new String[patchVersions.length + 1];
            System.arraycopy(patchVersions, 0, tempVersions, 0, patchVersions.length);
            tempVersions[tempVersions.length - 1] = "BaseVersion";
            patchVersions = tempVersions;
         }

         ArrayList list = uData.getNewFileGroup();
         boolean isVersionFound = true;

         for (int ix = 0; isVersionFound && ix < patchVersions.length; ix++) {
            String version = patchVersions[ix];

            for (int j = 0; isVersionFound && j < list.size(); j++) {
               NewFileGroup nfg = (NewFileGroup)list.get(j);
               String nfgVersion = nfg.getVersionName();
               if (nfgVersion.equals(version)) {
                  this.newFileList.addAll(nfg.getFilesList());
                  isVersionFound = false;
               }
            }
         }
      }

      this.fileNameList = this.replaceBackSlash(this.fileNameList);
      this.modifiedJars = this.replaceBackSlash(this.modifiedJars);
      this.newFileList = this.replaceBackSlash(this.newFileList);
   }

   public ArrayList filterFilesBasedOnContext(ArrayList inputList) {
      ArrayList listToReturn = new ArrayList();
      int size = inputList.size();

      for (int i = 0; i < size; i++) {
         String inputFile = (String)inputList.remove(0);
         if (!this.isThisContextSpecific(inputFile)) {
            if (inputFile.endsWith(".ujar")) {
               inputFile = inputFile.substring(0, inputFile.lastIndexOf(".ujar")) + ".jar";
            } else if (this.fileNameList.indexOf(inputFile) != -1) {
               listToReturn.add(inputFile);
            } else if (this.modifiedJars.indexOf(inputFile) != -1) {
               listToReturn.add(inputFile);
            }
         }
      }

      return listToReturn;
   }

   private boolean isThisContextSpecific(String fileName) {
      for (int i = 0; i < this.contextList.length; i++) {
         if (fileName.startsWith(this.contextList[i])) {
            return true;
         }
      }

      return false;
   }

   public ArrayList getNewFiles() {
      return this.newFileList;
   }

   public ArrayList getModifiedJars() {
      return this.modifiedJars;
   }

   private ArrayList replaceBackSlash(ArrayList list) {
      int size = list.size();

      for (int i = 0; i < size; i++) {
         String fileName = (String)list.get(i);
         list.set(i, Utils.getUnixFileName(fileName));
      }

      return list;
   }
}
