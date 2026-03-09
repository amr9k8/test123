package com.manageengine.ads.fw.onpremise.loadbalancing;

public class TableNameConstants {
   public static final class ADSCLUSTERBALANCERCONFIG {
      public static final String TABLE = "ADSClusterBalancerConfig";
      public static final String BALANCER_IP = "IP";
      public static final String BALANCER_PROTOCOL = "PROTOCOL";
      public static final String BALANCER_STATUS = "STATUS";
      public static final String BALANCER_PORT = "PORT";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String STATUS = "STATUS";
   }

   public static final class ADSCLUSTERFILEHISTORY {
      public static final String TABLE = "ADSClusterFileHistory";
      public static final String FILE_PATH = "FILE_PATH";
      public static final String LAST_MODIFIED_TIME = "LAST_MODIFIED_TIME";
   }

   public static final class ADSCLUSTERFILESTOWATCH {
      public static final String TABLE = "ADSClusterFilesToWatch";
      public static final String DIRECTORY = "DIRECTORY";
      public static final String FILE_NAMES = "FILE_NAMES";
      public static final String COPY_FILES_ON_CHANGE = "COPY_FILES_ON_CHANGE";
      public static final String SUB_FOLDER_DEPTH = "SUB_FOLDER_DEPTH";
   }

   public static final class ADSCLUSTERFILEVSNODE {
      public static final String TABLE = "ADSClusterFileVsNode";
      public static final String FILE_HISTORY_ID = "FILE_HISTORY_ID";
   }

   public static final class ADSCLUSTERIPRANGEVSNODE {
      public static final String TABLE = "ADSClusterIPRangeVsNode";
      public static final String ID = "ID";
      public static final String FROM_IP = "FROM_IP";
      public static final String TO_IP = "TO_IP";
      public static final String NODE_ID = "NODE_ID";
   }

   public static final class ADSCLUSTERNODEDETAILS {
      public static final String TABLE = "ADSClusterNodeDetails";
      public static final String NODE_ID = "NODE_ID";
      public static final String NODE_PROTOCOL = "NODE_PROTOCOL";
      public static final String NODE_NAME = "NODE_NAME";
      public static final String NODE_PORT = "NODE_PORT";
      public static final String NODE_IP = "NODE_IP";
      public static final String IS_SCHEDULER_NODE = "IS_SCHEDULER_NODE";
      public static final String IS_PRIMARY = "IS_PRIMARY";
   }

   public static final class ADSCLUSTERNODESTATUS {
      public static final String TABLE = "ADSClusterNodeStatus";
      public static final String STATUS = "STATUS";
      public static final String DESCRIPTON = "DESCRIPTION";
   }

   public static final class ADSCLUSTERPARAMS {
      public static final String TABLE = "ADSClusterParams";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String PARAM_VALUE = "PARAM_VALUE";
   }
}
