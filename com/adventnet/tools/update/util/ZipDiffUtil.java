package com.adventnet.tools.update.util;

import com.zoho.tools.util.FileUtil;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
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
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class ZipDiffUtil {
   private final int UNDETERMINED = -1001;
   private final String fileSep = System.getProperty("file.separator");
   private String productHome = ".";
   private ArrayList newFiles = new ArrayList();
   private ArrayList modFiles = new ArrayList();
   private ArrayList unModFiles = new ArrayList();
   private ArrayList delFiles = new ArrayList();
   private List<String> jarsWithAddedEntries = new ArrayList<>();
   private Set<String> serverFiles = new HashSet<>();
   private Map<String, Set<String>> folderPaths = new HashMap<>();
   private EnhancedFileFilter filterForCRC = null;
   private static boolean diffGeneratedInUS = false;
   private String relativeProductHome = null;
   private int BUFFER = 40960;
   private byte[] data = new byte[this.BUFFER];

   public static void setDiffGeneratedRegion(String region) {
      if (region.equals("US")) {
         diffGeneratedInUS = true;
      }
   }

   public ZipDiffUtil(ZipFile oldVersionZip, ZipFile newVersionZip, Properties props, boolean isAddJarEntries) {
      this.productHome = props.getProperty("ProductHome", ".");
      String localHome = "";
      EnhancedFileFilter diffFilter = (EnhancedFileFilter)props.get("ExcludeForDiff");
      if (props.containsKey("relativeProductHome")) {
         this.relativeProductHome = props.getProperty("relativeProductHome");
      }

      Hashtable oldFileDetails = this.getFileDetailsFromZip(localHome, oldVersionZip, diffFilter);
      Hashtable newFileDetails = this.getFileDetailsFromZip(localHome, newVersionZip, diffFilter);
      this.filterForCRC = (EnhancedFileFilter)props.get("ExcludeForCRC");
      if (isAddJarEntries) {
         Set oldKeySet = oldFileDetails.keySet();

         for (Object newKey : newFileDetails.keySet()) {
            String key = (String)newKey;
            if (!oldKeySet.contains(key)) {
               this.jarsWithAddedEntries.add(oldVersionZip.getName());
               break;
            }
         }
      }

      this.processFiles(oldFileDetails, newFileDetails);
   }

   public ZipDiffUtil(ZipFile oldVersionZip, ZipFile newVersionZip, Properties props) {
      this(oldVersionZip, newVersionZip, props, false);
   }

   public ZipDiffUtil(ZipFile oldVersionZip, File newDirectory, Properties props) {
      this.productHome = props.getProperty("ProductHome", ".");
      String localHome = Utils.getUnixFileName(newDirectory.getPath() + this.fileSep);
      EnhancedFileFilter diffFilter = (EnhancedFileFilter)props.get("ExcludeForDiff");
      Hashtable oldFileDetails = this.getFileDetailsFromZip(localHome, oldVersionZip, diffFilter);
      Hashtable newFileDetails = this.getFileDetailsFromDir(localHome, newDirectory, diffFilter);
      this.filterForCRC = (EnhancedFileFilter)props.get("ExcludeForCRC");
      this.processFiles(oldFileDetails, newFileDetails);
   }

   public ZipDiffUtil(File oldDirectory, File newDirectory, Properties props) {
      this.productHome = props.getProperty("ProductHome", ".");
      String localHome = Utils.getUnixFileName(oldDirectory.getPath() + this.fileSep);
      EnhancedFileFilter diffFilter = (EnhancedFileFilter)props.get("ExcludeForDiff");
      Hashtable oldFileDetails = this.getFileDetailsFromDir(localHome, oldDirectory, diffFilter);
      localHome = Utils.getUnixFileName(newDirectory.getPath() + this.fileSep);
      Hashtable newFileDetails = this.getFileDetailsFromDir(localHome, newDirectory, diffFilter);
      this.filterForCRC = (EnhancedFileFilter)props.get("ExcludeForCRC");
      this.processFiles(oldFileDetails, newFileDetails);
   }

   public ZipDiffUtil(File oldDirectory, ZipFile newVersionZip, Properties props) {
      this.productHome = props.getProperty("ProductHome", ".");
      String localHome = Utils.getUnixFileName(oldDirectory.getPath() + this.fileSep);
      EnhancedFileFilter diffFilter = (EnhancedFileFilter)props.get("ExcludeForDiff");
      Hashtable oldFileDetails = this.getFileDetailsFromDir(localHome, oldDirectory, diffFilter);
      Hashtable newFileDetails = this.getFileDetailsFromZip(localHome, newVersionZip, diffFilter);
      this.filterForCRC = (EnhancedFileFilter)props.get("ExcludeForCRC");
      this.processFiles(oldFileDetails, newFileDetails);
   }

   public ArrayList getNewFiles(EnhancedFileFilter filter) {
      return this.filterAndGetFiles(this.newFiles, filter);
   }

   public ArrayList getModifiedFiles(EnhancedFileFilter filter) {
      return this.filterAndGetFiles(this.modFiles, filter);
   }

   public ArrayList getDeletedFiles(EnhancedFileFilter filter) {
      return this.filterAndGetFiles(this.delFiles, filter);
   }

   public ArrayList getUnModifiedFiles(EnhancedFileFilter filter) {
      return this.filterAndGetFiles(this.unModFiles, filter);
   }

   public List<String> getJarFilesWithAddedEntries() {
      return Collections.unmodifiableList(this.jarsWithAddedEntries);
   }

   public Set<String> getServerFiles() {
      return this.filterAndGet(Collections.unmodifiableSet(this.serverFiles), this.delFiles);
   }

   public Map<String, Set<String>> getFolderPaths() {
      return Collections.unmodifiableMap(this.folderPaths);
   }

   private Set<String> filterAndGet(Set<String> serverFiles, ArrayList delFiles) {
      Set<String> serverFileSet = new HashSet<>();

      for (String serverFile : serverFiles) {
         if (!delFiles.contains(serverFile.toString())) {
            serverFileSet.add(serverFile);
         }
      }

      return serverFileSet;
   }

   private ArrayList filterAndGetFiles(ArrayList filesToFilter, EnhancedFileFilter filter) {
      if (filter == null) {
         return (ArrayList)filesToFilter.clone();
      } else {
         ArrayList list = new ArrayList();

         for (int i = 0; i < filesToFilter.size(); i++) {
            String fileName = (String)filesToFilter.get(i);
            if (filter.accept(fileName)) {
               list.add(fileName);
            }
         }

         return list;
      }
   }

   private Hashtable getFileDetailsFromDir(String localHome, File directory, EnhancedFileFilter filter) {
      Hashtable hashToReturn = new Hashtable();
      ArrayList dirList = new ArrayList();
      if (filter == null) {
         filter = new EnhancedFileFilter();
      }

      dirList.add(directory);

      while (dirList.size() > 0) {
         directory = (File)dirList.remove(0);
         if (directory.isDirectory()) {
            for (File tempFile : directory.listFiles()) {
               String absPath = tempFile.getPath();
               String relPath = Utils.getRelativeFileName(localHome, absPath);
               if (filter.accept(relPath)) {
                  if (tempFile.isDirectory()) {
                     dirList.add(tempFile);
                  } else {
                     ZipDiffUtil.ThinFileProps tfp = new ZipDiffUtil.ThinFileProps(absPath, relPath);
                     tfp.setLength(tempFile.length());
                     hashToReturn.put(relPath, tfp);
                  }
               }
            }
         } else {
            String absPath = directory.getPath();
            String relPath = Utils.getRelativeFileName(localHome, absPath);
            if (filter.accept(relPath)) {
               ZipDiffUtil.ThinFileProps tfp = new ZipDiffUtil.ThinFileProps(absPath, relPath);
               tfp.setLength(directory.length());
               hashToReturn.put(relPath, tfp);
            }
         }
      }

      return hashToReturn;
   }

   private Hashtable getFileDetailsFromZip(String localHome, ZipFile zipFile, EnhancedFileFilter filter) {
      Hashtable hashToReturn = new Hashtable();
      String relPath = null;
      String absPath = null;
      if (filter == null) {
         filter = new EnhancedFileFilter();
      }

      Enumeration en = zipFile.entries();

      while (en.hasMoreElements()) {
         ZipEntry zEntry = (ZipEntry)en.nextElement();
         if (!zEntry.isDirectory() && (this.relativeProductHome == null || zEntry.getName().startsWith(this.relativeProductHome))) {
            relPath = Utils.getUnixFileName(zEntry.toString());
            String[] serverFolders = new String[]{"bin", "conf", "lib", "webapps"};

            for (String serverFolder : serverFolders) {
               if (relPath.contains("/" + serverFolder + "/")) {
                  String serverPath = localHome + relPath;
                  this.serverFiles.add(serverPath);
                  Set<String> folderSet = new HashSet<>();
                  if (this.folderPaths.containsKey(serverFolder)) {
                     folderSet = this.folderPaths.get(serverFolder);
                  }

                  this.addFolderPaths(folderSet, serverFolder, serverPath);
                  this.folderPaths.put(serverFolder, folderSet);
               }
            }

            if (filter.accept(relPath)) {
               absPath = localHome + relPath;
               ZipDiffUtil.ThinFileProps tfp = new ZipDiffUtil.ThinFileProps(absPath, relPath);
               tfp.setLength(zEntry.getSize());

               try (InputStream inputStream = zipFile.getInputStream(zEntry)) {
                  tfp.setChecksum(FileUtil.getSHA512Checksum(inputStream));
               } catch (IOException var26) {
                  throw new RuntimeException(var26);
               }

               hashToReturn.put(relPath, tfp);
            }
         }
      }

      return hashToReturn;
   }

   private void addFolderPaths(Set<String> folderSet, String serverFolder, String serverPath) {
      String serverHome = serverPath.substring(0, serverPath.indexOf(serverFolder));
      String folderString = serverPath.substring(serverPath.indexOf(serverPath) + serverHome.length());
      String folderPath = "";
      String[] folders = folderString.split("/");

      for (int i = 0; i < folders.length; i++) {
         if (!folderPath.startsWith(serverHome)) {
            folderPath = serverHome;
         }

         String var9 = folderPath.endsWith("/") ? folderPath : folderPath + "/";
         folderPath = var9 + folders[i];
         folderSet.add(folderPath);
      }
   }

   public static void main(String[] args) throws Exception {
      Properties props = new Properties();
      ArrayList list = new ArrayList();
      list.add("*");
      props.put("ExcludeForCRC", new EnhancedFileFilter());
      ZipFile zf1 = null;
      ZipFile zf2 = null;

      try {
         zf1 = new ZipFile(args[0]);
         zf2 = new ZipFile(args[1]);
         ZipDiffUtil du = new ZipDiffUtil(zf1, zf2, props);
         System.out.println("================================================================================");
         System.out.println("                    NEW FILE");
         System.out.println(du.getNewFiles(null));
         System.out.println("================================================================================");
         System.out.println("================================================================================");
         System.out.println("                    NEW FILE");
         System.out.println(du.getNewFiles(null));
         System.out.println("================================================================================");
         System.out.println("================================================================================");
         System.out.println("                    NEW FILE");
         System.out.println(du.getNewFiles(null));
         System.out.println("================================================================================");
         System.out.println("================================================================================");
         System.out.println("                    NEW FILE");
         System.out.println(du.getNewFiles(null));
         System.out.println("================================================================================");
      } finally {
         if (zf2 != null) {
            zf2.close();
         }

         if (zf1 != null) {
            zf1.close();
         }
      }
   }

   private void processFiles(Hashtable oldFileDetails, Hashtable newFileDetails) {
      Enumeration en = oldFileDetails.keys();

      while (en.hasMoreElements()) {
         String key = (String)en.nextElement();
         ZipDiffUtil.ThinFileProps oldFileProps = (ZipDiffUtil.ThinFileProps)oldFileDetails.get(key);
         ZipDiffUtil.ThinFileProps newFileProps = (ZipDiffUtil.ThinFileProps)newFileDetails.get(key);
         if (newFileProps == null) {
            this.delFiles.add(key);
         } else if (oldFileProps.getLength() != newFileProps.getLength()) {
            this.modFiles.add(key);
         } else {
            String oldChecksum = oldFileProps.getChecksum();
            String newChecksum = newFileProps.getChecksum();
            if (oldChecksum != null && newChecksum != null && !oldChecksum.equals(newChecksum)) {
               this.modFiles.add(key);
            } else if (diffGeneratedInUS) {
               this.modFiles.add(key);
            } else {
               this.unModFiles.add(key);
            }
         }

         newFileDetails.remove(key);
      }

      this.newFiles.addAll(newFileDetails.keySet());
   }

   private class ThinFileProps {
      private long fileLength = -1001L;
      private String checksum = null;
      private String absPath = null;
      private String relPath = null;

      public ThinFileProps(String absPath, String relPath) {
         this.absPath = absPath;
         this.relPath = relPath;
      }

      public String getAbsPath() {
         return this.absPath;
      }

      public String getRelPath() {
         return this.relPath;
      }

      public void setLength(long fileLength) {
         this.fileLength = fileLength;
      }

      public void setChecksum(String checksum) {
         this.checksum = checksum;
      }

      public long getLength() {
         if (this.fileLength == -1001L) {
            File tempFile = new File(this.absPath);
            this.fileLength = tempFile.length();
         }

         return this.fileLength;
      }

      public String getChecksum() {
         if (this.checksum == null && (ZipDiffUtil.this.filterForCRC == null || ZipDiffUtil.this.filterForCRC.accept(this.relPath))) {
            this.checksum = FileUtil.getSHA512Checksum(new File(this.absPath));
         }

         return this.checksum;
      }

      @Override
      public String toString() {
         return "\nAbs File Name : "
            + this.absPath
            + "\nRel File Name : "
            + this.relPath
            + "\n  CRC     : "
            + this.checksum
            + "\n  Length  : "
            + this.fileLength
            + "\n";
      }
   }
}
