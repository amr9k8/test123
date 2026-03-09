package com.adventnet.persistence.internal;

import com.zoho.conf.Configuration;
import java.io.File;

public interface AppResources {
   String SERVER_HOME = System.getProperty("server.home") != null
      ? System.getProperty("server.home")
      : (
         System.getProperty("server_home") != null
            ? System.getProperty("server_home")
            : (Configuration.getString("app.home") != null ? Configuration.getString("app.home") : ".." + File.separator)
      );
   String PROCESS_REMOVE_COLUMN_INSTANTLY = Configuration.getString("process.removecolumn.instantly", "true");
   String IGNORE_UDT_ON_MISCONFIGURATION = Configuration.getString("ignore.udt.on.misconfiguration", "false");
   String ALLOW_SORTROWS_ON_IMMUTABLE_DO = Configuration.getString("allow.sortrows.on.immutable.do", "false");
   String TRANSFORM_CRITERIA_VALUE_ON_PERSIST = Configuration.getString("transform.criteria.value.on.persist", "false");
   String TRANSFORM_VALUE_FOR_CASEINSENSITIVITY = Configuration.getString("transform.value.for.caseinsensitivity", "false");
   String CRITERIA_VALIDATE_DATE_TIME_VALUES = Configuration.getString("criteria.validate.datetime.values", "false");
   String VALIDATE_CRITERIA_IN_MATCHES = Configuration.getString("validate.criteria.in.matches", "false");
   String DDPARSER_VALIDATE_DATATYPE = Configuration.getString("ddparser.validate.datatype", "true");
   String DO_ITERATOR_EXCEPTION_TYPE = Configuration.getString("do.iterator.exception.type", "");
   String DISABLE_CLONE_CHILDDO = Configuration.getString("disable.clone.childdo", "false");
   String GET_DATAOBJECT_CLONE_EXTENT = Configuration.getString("getdataobject.clone.extent", "all");
   boolean SQ_EQUALS_IGNORE_COLUMNORDER = Configuration.getBoolean("sq.equals.ignore.columnorder", "true");
   boolean EXPR_EQUALS_IGNORE_ARGUMENTS = Configuration.getBoolean("expr.equals.ignore.arguments", "true");
   boolean GET_TD_FOR_ANY_TABLENAME_CASE = Configuration.getBoolean("get.tabledefinition.for.any.tablenamecase");
   boolean HANDLE_EMPTYARRAY_FOR_INCRITERIA = Configuration.getBoolean("handle.emptyarray.for.incriteria");
   boolean VALIDATE_UPDATEQUERY = Configuration.getBoolean("validate.updatequery", "false");
   boolean VALIDATE_TEXTCOLUMN_MAXLENGTH = Configuration.getBoolean("validate.textcolumn.maxlength", "true");
   boolean IGNORE_DERIVEDTABLE_IN_SELECTCOLS_OF_DOB = Configuration.getBoolean("ignore.derivedtable.in.selectcols.of.dob", "true");
   boolean USE_MERGE_UPDATE_OLD_BEHAVIOR = Configuration.getBoolean("useMergeUpdateOldBehaviour", "false");
   boolean ERROR_FOR_UNKNOWN_REF_COL_IN_GETROW_JOIN = Configuration.getBoolean("error.for.unknown.ref.col.in.getrow.join", "false");
   boolean USE_COLALIAS_IN_GROUP_BY = Boolean.valueOf(Configuration.getString("use.colalias.in.groupby", "false"));
   boolean GENERATE_MULTI_AO_IN_SINGLE_ATQ = Boolean.valueOf(Configuration.getString("generate.multiao.in.single.atq", "false"));
   boolean DISABLE_QUERY_CACHE = Boolean.valueOf(Configuration.getString("disable.query.cache", "false"));
   boolean IGNORE_SQL_VALIDATION_ON_ZERO_DATE = Boolean.valueOf(Configuration.getString("ignore.sql.validation.on.zero.date", "false"));
   boolean TRANSFORM_UDT_CRITERIA_VALUE = Configuration.getBoolean("transform.udt.criteria.value");
   boolean TRANSFORM_NUMERIC_VALUE_TO_BOOLEAN = Boolean.valueOf(Configuration.getString("transform_numeric_value_to_boolean", "true"));
   boolean INIT_DEFAULT_VALUES_IN_CONSTRUCTED_ROW = Boolean.valueOf(
      com.zoho.sas.container.AppResources.getProperty("init_default_values_in_constructed_row", "true")
   );
   boolean UPDATE_DEFAULTVALUES_IN_CONSTRUCTED_ROW_ON_SET = Boolean.valueOf(
      com.zoho.sas.container.AppResources.getProperty("update.defaultvalues.in.constructed.row.on.set", "false")
   );
   boolean TREAT_EMPTYPK_ASNOCRITERIA = Boolean.valueOf(com.zoho.sas.container.AppResources.getProperty("treat.emptypk.asnocriteria", "true"));
   boolean DISABLE_DO_LOGGING = Configuration.getBoolean("disable.do.logging", "false");
   boolean CLONE_ROWS_IN_MERGE_INCOMINGDO = Configuration.getBoolean("clone.rows.in.merge.incomingdo", "true");
   boolean TREAT_NULLSTRING_AS_NULL_FOR_INCRITERIA = Configuration.getBoolean("treat.nullstring.as.null.for.incriteria", "true");
   boolean USE_OFFSETANDFETCH_FOR_RANGE = Boolean.valueOf(Configuration.getString("use.offsetandfetch.for.range", "false"));
   boolean ONLY_FULL_GROUPBY_IN_SELECT = Configuration.getBoolean("only.full.groupby.in.select", "true");
}
