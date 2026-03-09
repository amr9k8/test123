package com.adventnet.collaboration;

import com.adventnet.persistence.DataObject;

public interface Collaboration {
   void reserveDataSpace(String var1, String var2) throws Exception;

   void reserveDataSpace(String var1, String var2, String... var3) throws Exception;

   void reserveDataSpace(String var1, DataObject var2, String var3, String... var4) throws Exception;

   void reserveDataSpace(String var1) throws Exception;

   void reserveDataSpace(String var1, String... var2) throws Exception;

   void reserveDataSpace(String var1, DataObject var2, String... var3) throws Exception;

   default void reserveDataSpaceInCluster(String name, Long clusterId, String clusterTag) throws Exception {
   }

   void unreserveDataSpace(String var1) throws Exception;

   boolean dataSpaceExists(String var1) throws Exception;

   void associateDataSpaceName(String var1, String var2, DataObject var3, String... var4) throws Exception;

   void associateDataSpaceName(String var1, String var2, String... var3) throws Exception;

   void updateDataSpaceName(String var1, String var2) throws Exception;
}
