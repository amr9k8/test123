package com.manageengine.ads.fw.onpremise.loadbalancing.file;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.util.Rsp;
import org.jgroups.util.RspList;

public class FileWatcher {
   public static Logger logger = Logger.getLogger("ADSLogger");
   private static WatchService watchService;
   private static Map<Path, Set<String>> dirVsFiles = new HashMap<>();
   private static Map<WatchKey, Set<String>> watchKeysVsFiles = new HashMap<>();
   private static Map<WatchKey, Path> watchKeysVsDir = new HashMap<>();
   private static Map<Path, Boolean> dirVsCopyOnChange = new HashMap<>();
   private static Map<Path, Integer> dirVsFolderDepth = new HashMap<>();
   private static Path serverDir = Paths.get(System.getProperty("server.home"));

   public static void startWatchingFiles() {
      updateDirVsFiles();
      registerToWatchService();
      watchFiles();
   }

   private static void registerToWatchService() {
      for (Path directory : dirVsFiles.keySet()) {
         Path path = serverDir.resolve(directory);
         Set<String> fileNames = dirVsFiles.get(directory);
         if (!path.toFile().exists()) {
            path.toFile().mkdirs();
         }

         registerDirectoryToWatchService(directory, fileNames);
         if (fileNames.isEmpty()) {
            watchSubDirectories(directory);
         }
      }
   }

   private static void watchSubDirectories(Path directoryPath) {
      Integer dirDepth = dirVsFolderDepth.get(directoryPath);
      if (dirDepth != null && dirDepth >= 1) {
         Path path = serverDir.resolve(directoryPath);
         File[] filesList = path.toFile().listFiles();
         if (filesList == null) {
            logger.log(Level.SEVERE, "Error in copyFilesToCluster -- Not a directory or unable to fetch files from directory : {0}", path.toString());
         } else {
            for (File file : filesList) {
               if (file.isDirectory()) {
                  Path subDirectoryPath = directoryPath.resolve(file.getName());
                  dirVsFolderDepth.put(subDirectoryPath, dirDepth - 1);
                  Set<String> fileSet = new HashSet<>();
                  registerDirectoryToWatchService(subDirectoryPath, fileSet);
                  watchSubDirectories(subDirectoryPath);
               }
            }
         }
      }
   }

   private static void watchFiles() {
      try {
         while (true) {
            WatchKey watchKey = watchService.take();

            for (WatchEvent<?> event : watchKey.pollEvents()) {
               Path fileName = (Path)event.context();
               Set<String> fileNames = watchKeysVsFiles.get(watchKey);
               Path directory = watchKeysVsDir.get(watchKey);
               if (event.kind().equals(StandardWatchEventKinds.ENTRY_CREATE) || event.kind().equals(StandardWatchEventKinds.ENTRY_MODIFY)) {
                  try {
                     logger.log(Level.FINE, "Watch event : create or modify");
                     Boolean copyOnChange = dirVsCopyOnChange.get(directory) != null ? dirVsCopyOnChange.get(directory) : Boolean.TRUE;
                     if (copyOnChange && (fileNames.isEmpty() || fileNames.contains(fileName.toString()))) {
                        Path filePath = directory.resolve(fileName);
                        File file = serverDir.resolve(filePath).toFile();
                        if (file.isDirectory()) {
                           if (event.kind().equals(StandardWatchEventKinds.ENTRY_CREATE) && fileNames.isEmpty()) {
                              watchAndCopySubFiles(filePath);
                           }
                        } else if (isModified(directory.resolve(fileName))) {
                           updateFileLastModifiedTime(filePath);
                           copyFilesToCluster(directory, fileName);
                        }
                     }
                  } catch (Exception var9) {
                     logger.log(Level.INFO, "Exception while watching created/modified files", (Throwable)var9);
                  }
               } else if (event.kind().equals(StandardWatchEventKinds.ENTRY_DELETE)) {
                  logger.log(Level.FINE, "Watch event : delete");
               } else if (event.kind().equals(StandardWatchEventKinds.OVERFLOW)) {
                  logger.log(Level.FINE, "Watch event : overflow");
               } else {
                  logger.log(Level.FINE, "Watch event kind : {0}", event.kind().toString());
               }
            }

            if (!watchKey.reset()) {
               watchKeysVsDir.remove(watchKey);
               watchKeysVsFiles.remove(watchKey);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in watching files", (Throwable)var10);
      }
   }

   private static void registerDirectoryToWatchService(Path directory, Set<String> fileNames) {
      try {
         WatchKey watchKey = serverDir.resolve(directory)
            .register(watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
         watchKeysVsFiles.put(watchKey, fileNames);
         watchKeysVsDir.put(watchKey, directory);
      } catch (IOException var3) {
         logger.log(Level.INFO, "Exception ", (Throwable)var3);
      }
   }

   private static void updateFileLastModifiedTime(Path filePath) {
      if (ClusterUtil.isPrimaryNode()) {
         Long lastModified = serverDir.resolve(filePath).toFile().lastModified();
         ClusterUtil.setFileLastModifiedTime(filePath.toString(), lastModified);
      }
   }

   private static void watchAndCopySubFiles(Path directoryPath) {
      Integer dirDepth = getDirDepth(directoryPath);
      if (dirDepth >= 1) {
         Set<String> fileSet = new HashSet<>();
         registerDirectoryToWatchService(directoryPath, fileSet);
         Path path = serverDir.resolve(directoryPath);
         File[] filesList = path.toFile().listFiles();
         if (filesList == null) {
            logger.log(Level.SEVERE, "Error in copyFilesToCluster -- Not a directory or unable to fetch files from directory : {0}", path.toString());
         } else {
            for (File file : filesList) {
               String fileName = file.getName();
               if (file.isFile()) {
                  if (isModified(directoryPath.resolve(fileName))) {
                     updateFileLastModifiedTime(directoryPath.resolve(fileName));
                     copyFilesToCluster(directoryPath, Paths.get(fileName));
                  }
               } else if (file.isDirectory()) {
                  watchAndCopySubFiles(directoryPath.resolve(fileName));
               }
            }
         }
      }
   }

   private static Integer getDirDepth(Path directory) {
      Integer MAX_ITERATION = 100;
      int itr = 0;
      Stack<Path> folderPathStack = new Stack<>();
      Path currentFolder = directory;

      Integer dirDepth;
      for (dirDepth = dirVsFolderDepth.get(directory); dirDepth == null && itr < MAX_ITERATION; itr++) {
         folderPathStack.push(currentFolder);
         currentFolder = currentFolder.getParent();
         if (currentFolder == null) {
            return -1;
         }

         dirDepth = dirVsFolderDepth.get(currentFolder);
      }

      int tempDepth = dirDepth;

      while (tempDepth >= 0 && !folderPathStack.isEmpty()) {
         dirVsFolderDepth.put(folderPathStack.pop(), tempDepth--);
      }

      return dirDepth;
   }

   private static void copyFilesToCluster(Path directory, Path fileName) {
      byte[] bytes = null;
      File file = serverDir.resolve(directory).resolve(fileName).toFile();
      logger.log(Level.FINE, "Copying file : {0}", file.getAbsolutePath());
      if (file.isFile() && file.length() != 0L) {
         if (file != null && file.length() <= ClusterUtil.getClusterParam("FILE_WATCHER_MAX_FILE_SIZE", 41943040L)) {
            try (FileInputStream fis = new FileInputStream(file)) {
               bytes = new byte[fis.available()];
               fis.read(bytes);
               HashMap<String, byte[]> files = new HashMap<>();
               HashMap<String, Long> lastUpdated = new HashMap<>();
               files.put(File.separator + directory.resolve(fileName).toString(), bytes);
               lastUpdated.put(File.separator + directory.resolve(fileName).toString(), file.lastModified());
               HashMap<String, Object> data = new HashMap<>();
               data.put("OPERATION", "UPDATE_FILES");
               data.put("FILES", files);
               data.put("LAST_MODIFIED", lastUpdated);
               if (ClusterUtil.isPrimaryNode()) {
                  RspList<Object> rsps = ClusterManager.getInstance().sendMessage(data, (List<Address>)null, -1L);

                  for (Rsp rsp : rsps.values()) {
                     if (!rsp.hasException()) {
                        String nodeName = ClusterManager.getInstance().getName(rsp.getSender());
                        ClusterUtil.removeFileVsNode(directory.resolve(fileName).toString(), nodeName);
                        ClusterUtil.addFileVsNode(directory.resolve(fileName).toString(), nodeName);
                     }
                  }
               } else {
                  Address address = ClusterManager.getInstance().getAddress((String)ClusterUtil.getPrimaryNodeDetails().get("NODE_NAME"));
                  ClusterManager.getInstance().sendMessage(data, address, -1L);
               }

               logger.log(Level.FINE, "Copied file : {0}", file.getAbsolutePath());
            } catch (Exception var23) {
               logger.log(Level.SEVERE, "Error in copyFilesToCluster -- Manual copying might be done in this case");
            }
         } else {
            logger.log(Level.SEVERE, "Error in copyFilesToCluster -- File size might be exceeded.{0}", file.getAbsolutePath());
         }
      } else {
         logger.log(Level.SEVERE, "Error in copyFilesToCluster -- File not found or file length is zero.");
      }
   }

   private static void updateDirVsFiles() {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterFilesToWatch", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator<Row> rows = dataObject.getRows("ADSClusterFilesToWatch");

            while (rows.hasNext()) {
               Row row = rows.next();
               String dir = (String)row.get("DIRECTORY");
               String files = (String)row.get("FILE_NAMES");
               Integer depth = (Integer)row.get("SUB_FOLDER_DEPTH");
               Set<String> fileSet = new HashSet<>();
               if (files != null) {
                  String[] fileArr = files.split(",");

                  for (int i = 0; i < fileArr.length; i++) {
                     fileSet.add(fileArr[i]);
                  }
               }

               dirVsFiles.put(Paths.get(dir), fileSet);
               dirVsCopyOnChange.put(Paths.get(dir), (Boolean)row.get("COPY_FILES_ON_CHANGE"));
               if (depth == null) {
                  depth = 0;
               }

               dirVsFolderDepth.put(Paths.get(dir), depth);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception ", (Throwable)var9);
      }
   }

   public static boolean isModified(Path pathRelativeToServerDir) {
      if (pathRelativeToServerDir == null) {
         throw new IllegalArgumentException("Path cannot be null");
      } else {
         Path path = Paths.get(System.getProperty("server.home")).resolve(pathRelativeToServerDir);
         Long lastModified = path.toFile().lastModified();
         return !Objects.equals(lastModified, ClusterUtil.getFileLastModified(pathRelativeToServerDir.toString()));
      }
   }

   public static void copyFiles(List<String> addresses) {
      try {
         if (dirVsFiles == null || dirVsFiles.isEmpty()) {
            updateDirVsFiles();
         }

         for (Path dirPath : dirVsFiles.keySet()) {
            if (dirVsCopyOnChange.get(dirPath)) {
               Set<String> fileNames = dirVsFiles.get(dirPath);
               Integer folderDepth = dirVsFolderDepth.get(dirPath);
               if (folderDepth == null) {
                  folderDepth = 0;
               }

               copyFiles(dirPath, addresses, fileNames, folderDepth);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   private static void copyFiles(Path dirPath, List<String> nodeNames, Set<String> fileNames, Integer folderDepth) {
      if (folderDepth >= 0) {
         File dirFile = serverDir.resolve(dirPath).toFile();
         FileInputStream fis = null;

         try {
            byte[] bytes = null;
            File[] files = dirFile.listFiles();
            if (files != null) {
               for (int i = 0; i < files.length; i++) {
                  if (files[i].isFile() && (fileNames.isEmpty() || fileNames.contains(files[i].getName()))) {
                     String path = dirPath.toString();
                     boolean isModified = isModified(dirPath);
                     List<String> nodes = isModified ? nodeNames : getNonUpdatedNodes(nodeNames, path);
                     if (isModified) {
                        ClusterUtil.setFileLastModifiedTime(path, files[i].lastModified());

                        for (int j = 0; nodes != null && j < nodes.size(); j++) {
                           ClusterUtil.removeFileVsNode(path, nodes.get(j));
                           ClusterUtil.addFileVsNode(path, nodes.get(j));
                        }
                     }

                     if (nodes.size() > 0) {
                        fis = new FileInputStream(files[i]);
                        bytes = new byte[fis.available()];
                        fis.read(bytes);
                        fis.close();
                        HashMap<String, byte[]> file = new HashMap<>();
                        HashMap<String, Long> lastUpdated = new HashMap<>();
                        file.put(files[i].getPath().replace(System.getProperty("server.home"), ""), bytes);
                        lastUpdated.put(File.separator + path, files[i].lastModified());
                        HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
                        data.put("FILES", file);
                        data.put("LAST_MODIFIED", lastUpdated);
                        ClusterManager.getInstance().sendMessage(data, nodes);
                     }
                  } else if (files[i].isDirectory() && fileNames.isEmpty()) {
                     copyFiles(dirPath.resolve(files[i].getName()), nodeNames, fileNames, folderDepth - 1);
                  }
               }
            } else {
               logger.log(Level.SEVERE, "Error in copyFilesToCluster -- File path is not a directory or access denied : {0}", dirFile.toString());
            }
         } catch (Exception var18) {
            logger.log(Level.INFO, "Exception ", (Throwable)var18);
         } finally {
            CommonUtil.closeSilently(new AutoCloseable[]{fis});
         }
      }
   }

   private static List<String> getNonUpdatedNodes(List<String> nodeNames, String filePath) {
      List<String> nodes = new ArrayList<>();

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSClusterFileHistory");
         tables.add("ADSClusterFileVsNode");
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterFileVsNode", "NODE_ID"), ClusterUtil.getNodeIds(nodeNames).toArray(), 8);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSClusterFileHistory", "FILE_PATH"), filePath, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tables, criteria);
         Iterator<Row> rowIterator = dataObject.getRows("ADSClusterFileVsNode");
         if (dataObject.isEmpty()) {
            return nodeNames;
         }

         nodes.addAll(nodeNames);

         while (rowIterator.hasNext()) {
            Row r = rowIterator.next();
            String nodeName = ClusterUtil.getNodename((Long)r.get("NODE_ID"));
            if (nodes.contains(nodeName)) {
               nodes.remove(nodeName);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", var9.getMessage());
      }

      return nodes;
   }

   static {
      try {
         watchService = FileSystems.getDefault().newWatchService();
      } catch (IOException var1) {
         logger.log(Level.SEVERE, "Error creating newWatchService", (Throwable)var1);
      }
   }
}
