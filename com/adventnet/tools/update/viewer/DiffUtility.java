package com.adventnet.tools.update.viewer;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.Common;
import java.util.Hashtable;
import java.util.Properties;
import javax.swing.JFrame;

public class DiffUtility {
   private String productHome = ".";
   private String baseDirStructure = "AdventNet/WebNMS";
   private String ppmFile = null;
   private String pversion = null;
   private String pname = null;
   private JFrame frame = null;
   PatchQueryTool pqt = null;

   public DiffUtility(String phome, String ppm, String bDir, String pname, String pv, JFrame jf) {
      this.productHome = phome;
      this.ppmFile = ppm;
      this.pname = pname;
      this.pversion = pv;
      this.frame = jf;
   }

   public DiffUtility(JFrame jf, String pname, String pversion, String subprod, String patchFile) {
      this.productHome = getHomeDir();
      this.ppmFile = patchFile;
      this.pname = pname;
      this.pversion = pversion;
      this.frame = jf;
      if (this.validatePPM(patchFile, this.productHome, pname, pversion, this.frame)) {
         new ViewDialog(jf, this.productHome, pname, pversion, subprod, patchFile, this);
      }
   }

   public String[] getBaseNodeIDs() {
      Properties props = new Properties();
      String[] baseNodes = null;

      try {
         this.pqt = new PatchQueryTool(this.productHome, this.ppmFile, props);
         baseNodes = this.pqt.getBaseNodeIDs();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return baseNodes;
   }

   public Hashtable getDisplayVector(String[] nodeids) {
      Hashtable mapHash = new Hashtable();

      for (int dscount = 0; dscount < nodeids.length; dscount++) {
         String node = this.pqt.getDisplayName(nodeids[dscount]);
         mapHash.put(nodeids[dscount], node);
      }

      return mapHash;
   }

   public Hashtable getFileList(String node) {
      return this.pqt.getFileList(node);
   }

   public static String getHomeDir() {
      return UpdateManagerUtil.getHomeDirectory();
   }

   public void cleanResource() {
      this.pqt = null;
   }

   public DocumentNodeProps[] getDocumentNodes() {
      return this.pqt.getDocumentNodeProps();
   }

   private boolean validatePPM(String ppmf, String productHome, String pname, String pversion, JFrame frame) {
      String[] files = new String[]{"Patch/DiffViewer/conf/QueryPatch.xml"};
      Common cm = new Common(productHome, ppmf, true, pname);
      return cm.validateFile(frame, files);
   }

   public String getDisplayName(String name) {
      return this.pqt.getDisplayName(name);
   }
}
