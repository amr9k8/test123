package com.manageengine.ads.fw.common.table.constants;

import com.manageengine.ads.fw.common.table.filter.ADSUITableFilterDataProviderOptions;
import com.manageengine.ads.fw.common.table.model.ADSUITableModel;

public class ADSUITableConstants {
   public static class ADSUITableColumnConstants {
      public static final String ALIAS_NAME = "ALIAS_NAME";
      public static final String COLUMN_TABLENAME = "COLUMN_TABLENAME";
      public static final String FIELD_TYPE = "FIELD_TYPE";
      public static final String COLUMNNAME = "COLUMNNAME";
      public static final String ISSORTABLE = "ISSORTABLE";
      public static final String JOIN_ORDER = "JOIN_ORDER";
      public static final String PRIORITY = "PRIORITY";
      public static final String COLUMN_FUNCTION = "COLUMN_FUNCTION";
      public static final String BASE_TABLE_NAME = "BASE_TABLE_NAME";
      public static final String BASE_TABLE_COLUMN = "BASE_TABLE_COLUMN";
      public static final String JOIN_TABLE_NAME = "JOIN_TABLE_NAME";
      public static final String JOIN_TABLE_COLUMN = "JOIN_TABLE_COLUMN";
      public static final String JOIN_TYPE = "JOIN_TYPE";
      public static final String IS_INITIAL_TABLE = "IS_INITIAL_TABLE";
      public static final String DEFAULT_VALUE = "DEFAULT_VALUE";
      public static final String COLUMN_ID = "COLUMN_ID";
      public static final String GROUP_BY_TABLE = "GROUP_BY_TABLE";
      public static final String GROUP_BY_ALIAS_NAME = "GROUP_BY_COLUMN_ALIAS_NAME";
      public static final String GROUP_BY_COLUMN = "GROUP_BY_COLUMN";
      public static final String IS_GROUP_CRITERIA = "IS_GROUP_CRITERIA";
      public static final String DEFAULT_CRITERIA_COMPARATOR = "DEFAULT_CRITERIA_COMPARATOR";
      public static final String SEPERATOR = "SEPERATOR";
      public static final String CONFIG_ID = "CONFIG_ID";
      public static final String COLUMN_DISPLAY_TYPE = "COLUMN_DISPLAY_TYPE";
      public static final String TABLE_ID = "TABLE_ID";
      public static final String TABLEID = "TABLEID";
      public static final String TABLE_NAME = "NAME";
      public static final String ORDER = "ORDER";
      public static final String PARENT_ID = "PARENT_ID";
      public static final String FILTER_NAME = "FILTER_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String DISPLAY = "DISPLAY";
      public static final String FILTER_CLASS = "FILTER_CLASS";
      public static final String FILTER_METHOD = "FILTER_METHOD";
      public static final String TABLE_FILTER_ID = "TABLE_FILTER_ID";
   }

   public static class ADSUITableFilterConstants {
      public static final String FILTER_DATA = "filterData";
      public static final String CRITERIA_FILTER_DATA = "criteriaFilterData";
      public static final String USER_ID = "userId";
      public static final String RESOURCE_BUNDLE = "RESOURCE_BUNDLE";
      public static final String KEY = "key";
      public static final String VALUE = "value";
      public static final String NAME = "name";
      public static final String TITLE = "title";
      public static final String SELECTED = "selected";
      public static final String SEARCH = "search";
      public static final String CLASS = "class";
      public static final String METHOD = "method";
      public static final String DISPLAY = "display";

      public static class FilterOperations {
         public static final String GET_ALL_FILTERS = "GET_ALL_FILTERS";
         public static final String GET_ALL_VIEWS = "GET_ALL_VIEWS";
         public static final String GET_FILTER_CRITERIA = "GET_FILTER_CRITERIA";
      }

      public static class ViewConstants {
         public static final String VIEW_ID = "VIEW_ID";
         public static final String VIEW_NAME = "VIEW_NAME";
         public static final String VIEW_DESCRIPTION = "VIEW_DESCRIPTION";
         public static final String TABLEID = "TABLEID";
         public static final String FILTER_CRITERIA = "FILTER_CRITERIA";
         public static final String IS_PREDEFINED = "IS_PREDEFINED";
         public static final String PRIORITY = "PRIORITY";
         public static final String CREATED_BY = "CREATED_BY";
         public static final String PREDEFINED_VIEWS = "PREDEFINED_VIEWS";
         public static final String CUSTOM_VIEWS = "CUSTOM_VIEWS";
         public static final String VIEW_ADAPTER_IMPL_CLASS = "UI_TABLE_VIEW_ADAPTER_IMPL_CLASS";
      }

      public static class ViewOperations {
         public static final String CREATE_UPDATE_VIEW = "CREATE_UPDATE_VIEW";
         public static final String DELETE_VIEW = "DELETE_VIEW";
         public static final String GET_VIEW_DETAILS = "GET_VIEW_DETAILS";
      }
   }

   public static class ADSUITableModuleConstants {
      public static final String DB_DATA_FORMATTER = "CLIENT_TABLE_DB_DATA_FORMATTER_IMPL_CLASS";
      public static final String GROUPBY_CRITERIA = "groupByCriteria";
      public static final String WHERE_CLAUSE_CRITERIA = "whereClauseCriteria";
      public static final String FIELD_TYPE_PARAM = "fieldType";
      public static final String FIELD_NAME_PARAM = "fieldName";
      public static final String QUERY_CONDITION_PARAM = "queryCondition";
      public static final String LOGIC_PARAM = "logic";
      public static final String VALUE_PARAM = "value";
      public static final String AND = "and";
      public static final String OR = "or";
      public static final int TIMESTAMP = 110;
      public static final int NUMBER = 101;
      public static final int BOOLEAN = 120;
      public static final int TEXT = 102;
   }

   public static class ADSUITableNameConstants {
      public static final String ADSUICOLUMN_CONFIGURATIONS = "ADSUIColumnConfigurations";
      public static final String ADSUITABLE_DETAILS = "ADSUITableDetails";
      public static final String ADSUICOLUMN_TRANSFORM_CONFIGURATIONS = "ADSUIColumnTransformConfigurations";
      public static final String ADSUITABLE_FILTERS = "ADSUITableFilters";
      public static final String ADSUITABLE_CATEGORIESBAND = "ADSUITableCategoriesBand";
      public static final String ADSUINONCACHEABLE_TABLES = "ADSUINonCacheableTables";
      public static final String NAME = "NAME";
      public static final String ADSUITABLE_VIEWS = "ADSUITableViews";
      public static final String ADSUITABLE_VIEWS_VS_CATEGORIES = "ADSUITableViewsVsCategoriesBand";
      public static final String ADSUICOLUMN_DEFAULT_CRITERIA = "ADSUIColumnDefaultCriteria";
      public static final String ADSUICOLUMN_JOIN_DETAILS = "ADSUIColumnJoinDetails";
      public static final String ADSUICOLUMN_GROUP_DETAILS = "ADSUIColumnGroupDetails";
   }

   public static class ADSUITableSecurityConstants {
      public static final String ALLOWED_DATA_HANDLER_INTERFACE = ADSUITableModel.class.getName();
      public static final String ALLOWED_PARENT_CLASS = ADSUITableFilterDataProviderOptions.class.getName();
   }

   public static class ColumnTransformConstants {
      public static final String DEFAULT_ARGS = "defaultargs";
   }

   public static class RequestConstants {
      public static final String REQUEST_PARAM = "request";
      public static final String TABLE_NAME = "TABLE_NAME";
      public static final String OPERATION = "OPERATION";
      public static final String SUB_FILTERS = "SUB_FILTERS";
      public static final String OPTIONS = "options";
      public static final String ID = "id";
      public static final String DISPLAY = "DISPLAY";
      public static final String TYPE = "type";
      public static final String RUNTIME_TYPE = "runTimeType";
      public static final String VALUE_OPTIONS = "valueOptions";
      public static final String DATA_OBJECT = "DATA_OBJECT";
      public static final String COMPONENT = "COMPONENT";
      public static final String VALUE = "value";
      public static final String TITLE = "title";
      public static final String SERVER_VALUE = "SERVER_VALUE";
      public static final String CLIENT_VALUE = "CLIENT_VALUE";
      public static final String SEARCH_VALUE = "SEARCH_VALUE";
      public static final String START_FROM = "STARTFROM";
      public static final String LIMIT = "LIMIT";
      public static final String SORT_BY = "SORTBY";
      public static final String SORT_TYPE = "SORTTYPE";
   }
}
