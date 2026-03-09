package com.adventnet.db.migration.fkgraph;

import com.adventnet.db.adapter.DBAdapter;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class HierarchyProcessor {
   private static final Logger LOGGER = Logger.getLogger(HierarchyProcessor.class.getName());
   private List<Node> rootNodes = new ArrayList<>();
   protected Map<String, Node> tables = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   Map<Integer, Set<String>> nodeLevels = new TreeMap<>();
   private DataSource sourceDS = null;
   private DBAdapter srcDbAdapter = null;

   public HierarchyProcessor(List<String> allTableNames, DataSource sourceDS, DBAdapter srcDbAdapter) throws Exception {
      if (sourceDS == null) {
         throw new Exception("Source DataSource doesn't exists..Check the sourceDb is running or not");
      } else if (srcDbAdapter == null) {
         throw new Exception("Source DbAdapter doesn't exists..Check the adapter is initialised or not");
      } else {
         this.sourceDS = sourceDS;
         this.srcDbAdapter = srcDbAdapter;

         for (String tabName : allTableNames) {
            this.tables.put(tabName, new Node(tabName));
         }

         ExecutorService newFixedThreadPool = Executors.newFixedThreadPool(10);

         for (String tabName : this.tables.keySet()) {
            newFixedThreadPool.submit(new HierarchyProcessor.MapHierarchyNodes(tabName));
         }

         newFixedThreadPool.shutdown();
         this.waitForMapCompletion(newFixedThreadPool);

         for (Node node : this.tables.values()) {
            if (node.isRootNode()) {
               this.rootNodes.add(node);
               node.setLevel(1);
            }
         }

         for (Node nodex : this.rootNodes) {
            this.fillLevelMap(nodex, this.nodeLevels);
         }

         int tables = 0;
         LOGGER.info("Splitted levels.");

         for (Integer level : this.nodeLevels.keySet()) {
            tables += this.nodeLevels.get(level).size();
            LOGGER.info(this.nodeLevels.get(level).toString());
         }

         LOGGER.info("Total no of tables in DB :: " + allTableNames.size());
         LOGGER.info("Total no of tables in Hierarchy :: " + tables);
      }
   }

   public Collection<Set<String>> getLevels() {
      return this.nodeLevels.values();
   }

   public Set<String> getLevel(Integer level) {
      return this.nodeLevels.get(level);
   }

   public int getTotalLevels() {
      return this.nodeLevels.size();
   }

   private void fillLevelMap(Node node, Map<Integer, Set<String>> nodeLevels) {
      if (nodeLevels.containsKey(node.getLevel())) {
         nodeLevels.get(node.getLevel()).add(node.getNodeName());
      } else {
         Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
         names.add(node.getNodeName());
         nodeLevels.put(node.getLevel(), names);
      }

      for (Node child : node.getAllChildNodes()) {
         this.fillLevelMap(child, nodeLevels);
      }
   }

   private void waitForMapCompletion(ExecutorService pool) throws InterruptedException {
      LOGGER.info("Waiting for Hierarchy mapping completion");
      int threshold = 0;

      while (((ThreadPoolExecutor)pool).getActiveCount() != 0 || ((ThreadPoolExecutor)pool).getQueue().size() != 0) {
         if (threshold % 30 == 0) {
            LOGGER.info("Hierarchy mapping in progress ::: " + ((ThreadPoolExecutor)pool).getActiveCount());
            LOGGER.info("Hierarchy mapping pending task ::: " + ((ThreadPoolExecutor)pool).getQueue().size());
            threshold = 0;
         }

         threshold++;
         Thread.sleep(1000L);
      }
   }

   class MapHierarchyNodes implements Callable<Boolean> {
      private String tableName;

      public MapHierarchyNodes(String tableName) {
         this.tableName = tableName;
      }

      public Boolean call() throws Exception {
         ResultSet importedKeys = null;
         Connection connection = null;

         try {
            boolean processed = false;
            connection = HierarchyProcessor.this.sourceDS.getConnection();
            importedKeys = HierarchyProcessor.this.srcDbAdapter.getFKMetaData(connection, this.tableName);

            while (importedKeys.next()) {
               processed = true;
               String parentTableName = importedKeys.getString("PKTABLE_NAME");
               Node parentNode = HierarchyProcessor.this.tables.get(parentTableName);
               Node childNode = HierarchyProcessor.this.tables.get(this.tableName);
               HierarchyProcessor.LOGGER.info("New parent " + parentTableName + " identified for " + this.tableName);
               if (parentNode == null || childNode == null) {
                  HierarchyProcessor.LOGGER
                     .warning(
                        "Graph edges cannot be null.P["
                           + parentTableName
                           + " is null "
                           + (parentNode == null)
                           + "] C["
                           + this.tableName
                           + " is null "
                           + (childNode == null)
                           + "]"
                     );
               } else if (!parentTableName.equalsIgnoreCase(this.tableName)) {
                  childNode.addParent(parentNode);
                  parentNode.addChild(childNode);
               }
            }

            if (!processed) {
               HierarchyProcessor.LOGGER.warning("FK meta information not found for table " + this.tableName);
            }
         } catch (Throwable var19) {
            var19.printStackTrace();
         } finally {
            try {
               if (importedKeys != null) {
                  importedKeys.close();
               }
            } catch (SQLException var18) {
            }

            try {
               if (connection != null) {
                  connection.close();
               }
            } catch (SQLException var17) {
               var17.printStackTrace();
            }
         }

         return Boolean.TRUE;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
