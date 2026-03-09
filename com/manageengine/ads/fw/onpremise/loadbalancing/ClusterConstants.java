package com.manageengine.ads.fw.onpremise.loadbalancing;

import java.io.File;

public class ClusterConstants {
   public static final String INSTALL_PGSQL_AS_SERVICE = "INSTALL_PGSQL_AS_SERVICE";
   public static final String BALANCER_STICKY_COOKIE_NAME = "BALANCER_STICKY_COOKIE_NAME";
   public static final String BALANCER_MAX_THREADS = "BALANCER_MAX_THREADS";
   public static final String BALANCER_ACCESS_URL = "BALANCER_ACCESS_URL";
   public static final String IS_BUILTIN_BALANCER_ENABLED = "IS_BUILTIN_BALANCER_ENABLED";
   public static final String ACTIVE = "ACTIVE";
   public static final String INACTIVE = "INACTIVE";
   public static final String CLUSTER_PORT = "CLUSTER_PORT";
   public static final String CLUSTER_AUTH_VALUE = "CLUSTER_AUTH_VALUE";
   public static final String CLUSTER_EC_KEY = "CLUSTER_EC_KEY";
   public static final String IS_EXTERNAL_DB = "IS_EXTERNAL_DB";
   public static final String IS_CLUSTER_ENABLED = "IS_CLUSTER_ENABLED";
   public static final String PGSQL_SERVICE_NAME = "PGSQL_SERVICE_NAME";
   public static final String PG_CONF_FILE_NAME = "PG_CONF_FILE_NAME";
   public static final String WRAPPER_CONF_PATH = System.getProperty("server.home") + File.separator + "conf" + File.separator + "wrapper.conf";
   public static final String IS_CLUSTER_PRIMARY = "IS_CLUSTER_PRIMARY";
   public static final String BALANCER_PORT = "BALANCER_PORT";
   public static final String BALANCER_HEADER_VALUE = "BALANCER_HEADER_VALUE";
   public static final int SERVER_STARTED_STATUS = 2;
}
