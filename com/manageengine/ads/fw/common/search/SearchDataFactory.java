package com.manageengine.ads.fw.common.search;

import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.logsourceconfig.SearchTopLeastDataHandlerAdapter;
import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import com.manageengine.ads.fw.common.search.adapters.FieldAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogSearchDataRetrievalAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogSearchFormattingAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogSearchInitialDataAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogSearchPreprocessAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogTypeCacheAdapter;
import com.manageengine.ads.fw.common.search.adapters.SaveSearchAdapter;
import com.manageengine.ads.fw.common.search.adapters.SearchCustomizationAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SearchDataFactory {
   private static final Logger LOGGER = Logger.getLogger(SearchDataFactory.class.getName());
   private static Properties searchConfigProperties = null;
   private static final String SERVER_HOME = System.getProperty("server.home");
   private static final String SEARCH_CONFIG_PATH = SERVER_HOME + ObjectFactory.getServiceProperty("ads.search.config_properties.file_path");
   private static SearchDataFactory instance;
   private static ObjectFactory objectFactory;
   public static final List<String> CRITERIABUILDER_EXCLUDED_FIELDS = Arrays.asList(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.criteriabuilder.excluded.fields", "")).split(",")
   );
   public static final List<String> FIELD_SELECTION_EXCLUDED_FIELDS = Arrays.asList(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.field.selection.excluded.fields", "")).split(",")
   );
   public static final long MAX_NUM_SAVED_SEARCH = Long.parseLong(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.saved_search.max_limit", String.valueOf(Integer.MAX_VALUE)))
   );
   public static final long MAX_NUM_SEARCH_HISTORY = Long.parseLong(Objects.requireNonNull(getSearchConfigProperty("ads.search.history.max_limit", "50")));
   public static final long MAX_TAG_LIMIT = Long.parseLong(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.tag.max_limit", String.valueOf(Integer.MAX_VALUE)))
   );
   public static final List<String> FIELDFORMAT_TIME_FIELDS = Arrays.asList(
      Objects.requireNonNull(ObjectFactory.getServiceProperty("ads.zlogs.fieldformat.time.fields", "")).split(",")
   );
   public static final List<String> FIELDFORMAT_SIZE_FIELDS = Arrays.asList(
      Objects.requireNonNull(ObjectFactory.getServiceProperty("ads.zlogs.fieldformat.size.fields", "")).split(",")
   );
   public static final ArrayList<String> CLICK_DISABLED_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.click.disabled.fields", "")).split(","))
   );
   public static final ArrayList<String> KEY_CLICK_DISABLED_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.key.click.disabled.fields", "")).split(","))
   );
   public static final ArrayList<String> EXCLUDE_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.exclude.fields", "")).split(","))
   );
   public static final ArrayList<String> TAG_EXCLUDED_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.tag.excluded.fields", "")).split(","))
   );
   public static final ArrayList<String> EXPORT_EXCLUDED_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.export.excluded.fields", "")).split(","))
   );
   public static final List<String> UNKNOWN_LOGTYPE_FIELDS = Arrays.asList(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.logs.unknownlogtypeviewfields", "")).split(",")
   );
   public static final ArrayList<String> SEARCH_DEFAULT_FIELDS = new ArrayList<>(
      Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.fields.fieldSelection.defaultFields", "")).split(","))
   );
   public static final List<String> UNINDEXED_FIELDS = Arrays.asList(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.zlogs.unindexed.fields", "")).split(",")
   );
   public static final List<String> BYTE_FIELDS = Arrays.asList(Objects.requireNonNull(getSearchConfigProperty("ads.search.zlogs.byte.fields", "")).split(","));
   public static final List<String> MESSAGE_HIDDEN_LOGTYPES = Arrays.asList(
      Objects.requireNonNull(getSearchConfigProperty("ads.search.message.hidden.logtypes", "")).split(",")
   );

   protected SearchDataFactory() throws Exception {
      if (new File(SEARCH_CONFIG_PATH).exists()) {
         searchConfigProperties = ObjectFactory.getProperties(SEARCH_CONFIG_PATH);
      }
   }

   public static SearchDataFactory getInstance() throws Exception {
      if (instance == null) {
         instance = new SearchDataFactory();
      }

      return instance;
   }

   private static ObjectFactory getObjectFactory() throws Exception {
      if (objectFactory == null) {
         objectFactory = ObjectFactory.getInstance();
      }

      return objectFactory;
   }

   public static String getSearchConfigProperty(String key, String defaultValue) {
      try {
         getInstance();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting ObjectFactory instance", (Throwable)var3);
      }

      return searchConfigProperties != null ? searchConfigProperties.getProperty(key, defaultValue) : null;
   }

   public static String getSearchConfigProperty(String key) {
      return getSearchConfigProperty(key, null);
   }

   public static FeatureAdapter getFeatureAdapter() throws Exception {
      return getObjectFactory().getFeatureAdapter();
   }

   public static LogSearchInitialDataAdapter getSearchInitialDataImpl() throws Exception {
      return (LogSearchInitialDataAdapter)getObjectFactory().getImpl("SEARCH_INITIAL_DATA_IMPL");
   }

   public static FieldAdapter getLogTypeFieldImpl(Boolean needNewInstance) throws Exception {
      return (FieldAdapter)getObjectFactory().getImpl("LOGTYPE_FIELD_IMPL", needNewInstance);
   }

   public static LogTypeCacheAdapter getLogTypeCacheImpl() throws Exception {
      return (LogTypeCacheAdapter)getObjectFactory().getImpl("LOGTYPE_CACHE_IMPL");
   }

   public static SearchCustomizationAdapter getSearchProductCustomizationImpl(Boolean needNewInstance) throws Exception {
      return (SearchCustomizationAdapter)getObjectFactory().getImpl("SEARCH_PRODUCT_CUSTOMIZATION_IMPL", needNewInstance);
   }

   public static SaveSearchAdapter getSaveSearchImpl() throws Exception {
      return (SaveSearchAdapter)getObjectFactory().getImpl("SAVE_SEARCH_IMPL_CLASS");
   }

   public static LogSearchPreprocessAdapter getSearchPreProcessImpl() throws Exception {
      return (LogSearchPreprocessAdapter)getObjectFactory().getImpl("SEARCH_PRE_PROCESS_IMPL");
   }

   public static LogSearchDataRetrievalAdapter getSearchDataRetrievalImpl() throws Exception {
      return (LogSearchDataRetrievalAdapter)getObjectFactory().getImpl("SEARCH_DATA_RETRIEVAL_IMPL");
   }

   public static SearchTopLeastDataHandlerAdapter getTopLeastDataHandlerImpl() throws Exception {
      return (SearchTopLeastDataHandlerAdapter)getObjectFactory().getImpl("SEARCH_TOP_LEAST_DATA_HANDLER_IMPL");
   }

   public static DataSource getSearchExportDataSourceImpl(Boolean needNewInstance) throws Exception {
      return (DataSource)getObjectFactory().getImpl("EXPORT_DATA_SOURCE_IMPL_CLASS", needNewInstance);
   }

   public static LogSearchFormattingAdapter getSearchFormattingImpl(Boolean needNewInstance) throws Exception {
      return (LogSearchFormattingAdapter)getObjectFactory().getImpl("SEARCH_FORMATTING_IMPL", needNewInstance);
   }

   public static QueryExecutor getSearchQueryExecutorImpl(Boolean needNewInstance) throws Exception {
      return (QueryExecutor)getObjectFactory().getImpl("SEARCH_QUERY_EXECUTOR", needNewInstance);
   }
}
