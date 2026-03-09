package com.adventnet.db.persistence.metadata.parser;

public enum ValidationsCodeStore {
   ALREADY_TEMPLATEHANDLER_DEFINED_FOR_MODULE("DDE01", "Already a template-meta-handler is defined for the module:{0}", "MetaDataException", "", ""),
   ALREADY_DCTYPE_DEFINED_FOR_MODULE("DDE02", "Already a dc-type is defined for the module:{0}", "MetaDataException", "", ""),
   DCTYPE_NOT_DEFINED("DDE03", "dc-type :: {0}  not defined in dynamic-column-types.props", "MetaDataException", "", ""),
   TABLE_NAME_CANNOT_BE_NULL("TLE01", "TableName cannot be null/empty", "", "Exception", "Set a name for this table."),
   TABLE_NAME_ALREADY_EXISTS(
      "TLE02", "Table with name {0} is already defined. Please use a different name", "", "Exception", "This tableName already exists,use a different name."
   ),
   TABLE_NAME_LENGTH_SHOULD_NOT_EXCEED_DBOBJECT_NAMELENGTH(
      "TLE03",
      "The tableName [ {0} ] has [ {1} ] characters but it should not exceed {2}.",
      "MetaDataException",
      "Exception",
      "Rename table with name of length less than {1}"
   ),
   TEMPLATE_TABLE_DOESNOT_HAVE_DCTYPE(
      "TLE04", "Template table [ {0} ] cannot have dynamic column type", "MetaDataException", "Exception", "Remove DC Type from this table"
   ),
   UNIQUE_TAG_IN_COLUMN_USE_UK(
      "CLW01",
      "Don''t use unique true/false tag for the column [{0}] in table [{1}], as it will be deprecated from MICKEYLITE_5000",
      "logWarning",
      "Warning",
      "Remove Unique true/false tag from this column"
   ),
   PRECISION_TAG_ONLY_IN_DEC_DOUB_COL(
      "CLW02",
      "Precision can be set only for FLOAT/DOUBLE/DECIMAL Datatypes - Here the datatype is [{0}] for the column [{1}.{2}]",
      "MetaDataException",
      "Warning",
      "Remove Precision Tag from this column"
   ),
   NO_NULLABLE_TAG(
      "CLW03",
      "Primary Key column [{0}] has no nullable tag or has nullable value true for table [{1}]",
      "logWarning",
      "Warning",
      "Add Nullable Tag or change nullable as true in this PK Column"
   ),
   DONT_SET_DEFAULT_VALUE(
      "CLW04",
      "Don''t set String DataType in Default Value for the column [{0}] having numeric DataType [{1}] in table [{2}]",
      "logWarning",
      "Warning",
      "Remove Default Value Tag from this column"
   ),
   COLUMN_WITH_DEFAULT_VALUE_NOT_NULL(
      "CLW05",
      "The default value is Set and the null values allowed.This will violate the usecase of allowing nulls for the column {0} in table {1}. This warning is just a suggestion,it will not be resolved by DDEditor.",
      "",
      "Warning",
      "Remove the default Value from this column"
   ),
   COLUMN_WITH_DEFAULT_VALUE_NULL(
      "CLW06",
      "The default value is Set as null and the null values are not allowed.This will violate the usecase of not allowing nulls for the column {0} in table {1} . This warning is just a suggestion,it will not be resolved by DDEditor.",
      "",
      "Warning",
      "Remove the default Value from this column"
   ),
   COLUMN_NAME_NOT_DEFINED(
      "CLE01", "Column name is not defined for a column in table {0}.", "", "Exception", "Column Name is not defined.Define the column name."
   ),
   COLUMN_NAME_ALREADY_DEFINED(
      "CLE02",
      "Column with name {0} is already defined in table {1} . Please use unique column names within a table definition",
      "MetaDataException",
      "Exception",
      "Column Name already exist.Use unique name"
   ),
   COLUMN_NAME_LENGTH_EXCEEDS_DBOBJECT_NAMELENGTH(
      "CLE03",
      "The columnName :: [{0}] of tableName :: [{1}] has [{2}] characters but it should not exceed {3}.",
      "MetaDataException",
      "Exception",
      "Rename the column with nameLength less than {3}"
   ),
   COLUMN_NAME_DYJSONCOL("CLE04", "Column Name cannot be DYJSONCOL. This name is used for internal purpose", "IllegalArgumentException", "", ""),
   ALLOWED_VALUES_FROMVAL_GREATER_THAN_TOVAL(
      "CLE05",
      "The Fromvalue \"{0}\" is greater than To value \"{1}\" for the column \"{2}\" of table \"{3}\"",
      "",
      "Exception",
      "Change From Value smaller than To value"
   ),
   PRECISION_HAS_NEGATIVE_VALUE(
      "CLE05", "precision cannot have negative value. Check [{0}.{1}]", "MetaDataException", "Exception", "Precision in this column cannot have negative value"
   ),
   ALLOWED_VALUES_NOT_ALLOWED_BLOB(
      "CLE06",
      "Allowed-values not allowed for BLOB Data Types for column[{0}]",
      "",
      "Exception",
      "Remove Allowed values Tag since not supported in BLOB/SBLOB column"
   ),
   GENERATOR_NAME_NULL_OR_EMPTY(
      "CLE07",
      "Generator Name should not be null or Empty for UniqueValueGeneration for table {0} . Kindly set the Generator Name for UniqueValueGeneration in this column",
      "",
      "Exception",
      "Set Generator name for UVG in this column"
   ),
   COLUMN_DEFINED_IN_NAMECOLUMN_DOESNOT_EXIST(
      "CLE08",
      "No Such Column [{0}] Specified in this TableDefinition :: [{1}] but specified in the UniqueValueGeneration.",
      "MetaDataException",
      "Exception",
      "Remove this column from name-column since it does not exist"
   ),
   COLUMN_DEFINED_IN_NAMECOLUMN_NOTUNIQUE(
      "CLE09",
      "Column [{0}] of the table [{1}], which is specified as NAME_COLUMN should be UNIQUE.",
      "MetaDataException",
      "Exception",
      "Remove this column from name-column as it is not unique."
   ),
   MAX_SIZE_MORE_THAN_PRECISION(
      "CLE10",
      "max-size for the column [{0}.{1}] should be more than [{2}] when its precision is [{3}].",
      "MetaDataException",
      "Exception",
      "MaxSize of this column should be more than {2}"
   ),
   INVALID_VALUE_UNIQUE_TAG(
      "CLE11",
      "Invalid value \"{0}\" defined for unique attribute for \"{1}\".\"{2}\" column. It has to be either 'true' or 'false'.",
      "",
      "Exception",
      "The unique Attribute in this column should have true or false"
   ),
   INVALID_VALUE_NULLABLE_TAG(
      "CLE12",
      "Invalid value \"{0}\" defined for <nullable> attribute for \"{1}\".\"{2}\" column. It has to be either 'true' or 'false'.",
      "MetaDataException",
      "Exception",
      "The nullable Attribute in this column should have true or false"
   ),
   UNKNOWN_DATA_TYPE_IN_COLUMN(
      "CLE13", "Unknown data-type in column.", "IllegalArgumentException", "Exception", "Change the data-type in this column to known data-type."
   ),
   PRIMARY_KEY_NAME_TABLE_NAME(
      "PKW01", "Primary Key Name [{0}]  is same as Table Name for the table {1}", "logWarning", "Warning", "Rename Primary key it should be same as TableName"
   ),
   PRIMARY_KEY_NAME_COLUMN_NAME(
      "PKW02",
      "The primary key name {0} is same as a column name in the table {1}",
      "",
      "Exception",
      "Rename this primary key constraint as its name is same as a column name in this table"
   ),
   PRIMARY_KEY_NAME_DUP_COLS(
      "PKW03", "Primary Key {0} in table {1} contains duplicate columns {2}", "logWarning", "Warning", "Remove the duplicate column from this PK"
   ),
   PRIMARY_KEY_HAS_NO_BIGINT_COLUMN("PKW04", "TableName :: [{0}] has no BIGINT Column in its PK.", "logWarning", "", ""),
   FOREIGN_KEY_NAME_TABLE_NAME(
      "FKW01", "Foreign Key Name [{0}] is same as Table Name", "logWarning", "Warning", "Rename this Foreign key as it is same as tableName"
   ),
   DUPLICATE_FOREIGN_KEY(
      "FKW02", "The Foreign Key [{0}] is same as Foreign key [{1}] in the table [{2}]", "logWarning", "Warning", "Remove this duplicate Foreign key"
   ),
   DUPLICATE_FOREIGN_KEY_NAMES(
      "FKW03",
      "Foreign keys have the same name [{0}] in the table [{1}]",
      "logWarning",
      "Warning",
      "Rename this Foreign key name as it has duplicate name in this table"
   ),
   REMOVE_ISBIDIRECTIONAL_TAG_FROM_FK(
      "FKW04",
      "The isBidirectional attribute is no longer supported from MICKEYLITE_5000.Please remove this attribute in foreign key[{0}]",
      "logWarning",
      "Warning",
      "Remove Bidirectional Attribute from this FK"
   ),
   FOREIGN_KEY_DOESNOT_REFER_PK("FKW05", "TableName :: [{0}] FKName :: [{1}] doesnot refer a PrimaryKey.", "logWarning", "", ""),
   FOREIGN_KEY_REFERENCE_TABLE_DOESNOT_EXIST(
      "FKE01",
      "The Foreign-key \"{0}\" in the table \"{1}\" is Referring a non-existing tableName :: \"{2}\"",
      "MetaDataException",
      "Exception",
      "Remove or change the reference table name as it doesnot exist"
   ),
   FK_LOCAL_OR_REF_COLUMN_NOT_DEFINED(
      "FKE02",
      "Error in Foreign Key definition: {0}. Either of local column or reference column not defined",
      "MetaDataException",
      "Exception",
      "Define the local or reference column for this foreign key. {0}"
   ),
   FK_NAME_SAME_AS_COLUMN_NAME(
      "FKE03",
      "Foreign key name {0} is same as a column name in the table {1}",
      "logWarning",
      "Exception",
      "Rename this foreign key constraint as its name is same as a column name in this table"
   ),
   FK_NAME_SAME_AS_PK_NAME(
      "FKE04",
      "Primary Key Name [{0}]  is same as Foreign Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename the Foreign key name as it is same as PK"
   ),
   NON_TEMPLATE_TABLE_REFERS_TEMPLATE_TABLE(
      "FKE05",
      "A non-template(child) table cannot refer a template(parent) table. Hence this FK {0} is not valid.The non template table should refer only a non-template table.",
      "IllegalArgumentException",
      "Exception",
      "The non template table should refer only a non-template table."
   ),
   FK_NAME_EXCEEDS_DB_CONSTRAINT_LENGTH(
      "FKE06",
      "The FKname \"{0}\" size \"{1}\" should not exceed {2} in table \"{3}\".",
      "IllegalArgumentException",
      "Exception",
      "The fkname length should be less than 60"
   ),
   FK_NAME_NULL(
      "FKE07",
      "The Name of the Foreignkey Definition in the table {0} should not be null",
      "IllegalArgumentException",
      "Exception",
      "The foreign key name cannot be null or empty in this table {0}"
   ),
   FK_CONTAINS_NO_COLUMNS(
      "FKE08",
      "Foreign key \"{0}\" of table \"{1}\" doesn't contain foreign-key columns.",
      "IllegalArgumentException",
      "Exception",
      "Add local and reference columns to this fk constraint."
   ),
   PARENT_COLUMN_DOESNT_EXIST(
      "FKE09",
      "Parent Column \"{0}.{1}\" defined in the foreign-key \"{2}\" doesn''t exists.",
      "IllegalArgumentException",
      "Exception",
      "Use the reference column that exists."
   ),
   CHILD_COLUMN_DOESNT_EXISTS(
      "FKE10",
      "Child Column \"{0}.{1}\" defined in the foreign-key \"{2}\" doesn''t exists.",
      "IllegalArgumentException",
      "Exception",
      "Use the local column that exists."
   ),
   PARENT_CHILD_COLUMN_DIFFERENT_DATATYPES(
      "FKE11",
      "The Parent Column \"{0}.{1}\" dataType \"{2}\" and the child column \"{3}.{4}\" dataType \"{5}\" are not same in the foreign-key \"{6}\".",
      "IllegalArgumentException",
      "Exception",
      "The parent and child columns involved in Foreign key should have same datatypes."
   ),
   BLOB_COLUMN_IN_FK(
      "FKE12",
      "\"{0}\" dataType column \"{1}.{2}\" cannot participate in foreign-key \"{3}\".",
      "IllegalArgumentException",
      "Exception",
      "The column with BLOB/SBLOB/SCHAR datatype cannot participate in FK"
   ),
   CHAR_COLUMN_MAX_SIZE_GREATER_THAN_255_IN_FK(
      "FKE13",
      "CHAR column \"{0}.{1}\" with max-size {2} greater than 255 or lesser than 0 cannot participate in foreign-key \"{3}\".",
      "IllegalArgumentException",
      "Exception",
      "Remove the foreign key that has CHAR/NCHAR column with max size greater than 255 or less than 0."
   ),
   CHILD_PARENT_COLUMNS_HAVE_DIFFERENT_MAXLENGTHS(
      "FKE14",
      "The Parent Column \"{0}.{1}\" max-size \"{2}\" and the child column \"{3}.{4}\" max-size \"{5}\" are not same in the foreign-key \"{6}\".",
      "IllegalArgumentException",
      "Exception",
      "The parent and child columns max lengths involved in Foreign key should be same."
   ),
   PARENT_CHILD_COLUMNS_ARE_NOT_UNIQUE(
      "FKE15",
      "The Parent columns {0} referred in the foreign-key \"{1}\" of table \"{2}\" were not unique.",
      "IllegalArgumentException",
      "Exception",
      "The Parent and Child column should be unique."
   ),
   PARENT_DATATYPE_NOT_REFERENCEABLE(
      "FKE16",
      "Parent is not referenceable! for the data type [{0}]",
      "IllegalArgumentException",
      "Exception",
      "The Parent column's datatype should be a referenceable datatype."
   ),
   CHILD_DATATYPE_CANNOT_BE_REFERENCED_FOR_PARENT_DATATYPE(
      "FKE17",
      "Child data type : {0} cannot be referenced for parent data type : {1}",
      "IllegalArgumentException",
      "Exception",
      "The child column datatype should be referenceable for parent datatype."
   ),
   CHILD_DATATYPE_NOT_REFERENCEABLE(
      "FKE18",
      "Child column is not referenceable! for the data type [{0}]",
      "IllegalArgumentException",
      "Exception",
      "The Child column's datatype should be a referenceable datatype."
   ),
   UNIQUE_KEY_NAME_TABLE_NAME(
      "UKW01", "Unique Key Name [{0}] is same as Table Name", "logWarning", "Warning", "Rename this UK as its name is same as Table name"
   ),
   DUPLICATE_UNIQUE_KEY(
      "UKW02",
      "The Unique Key [{0}] for table [{1}]  as it is same as Unique Key [{2}]",
      "logWarning",
      "Warning",
      "Remove this Unique Key as it is duplicate in this table"
   ),
   DUPLICATE_UNIQUE_KEY_NAMES("UKW03", "Unique keys have the same name [{0}] for table [{1}]", "logWarning", "Warning", "Rename UK as it has duplicate names"),
   DUPLICATE_COLUMNS_IN_UK(
      "UKW04", "Unique key [{0}] for table [{1}]  has duplicate columns {2}", "logWarning", "Warning", "Remove the duplicate column {2} in this Unique key"
   ),
   UNIQUE_TAG_IN_PKCOLUMN(
      "UKW05", "Unique key [{0}]  columns participates in Primary Key [{1}] ", "logWarning", "Warning", "Remove UK since it columns participate in PK"
   ),
   UNIQUE_KEY_NAME_SAME_AS_COLUMN_NAME(
      "UKW06",
      "The unique key name {0} is same as column name in the table {1}",
      "logWarning",
      "Exception",
      "Rename this unique key constraint as its name is same as a column name in this table"
   ),
   UNIQUE_KEY_NAME_SAME_AS_FKNAME(
      "UKW07",
      "Unique Key Name  [{0}]  is same as Foreign Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename this UK as it is same as FK name in this table"
   ),
   UNIQUE_KEY_NAME_AS_PKNAME(
      "UKW08",
      "Unique Key Name  [{0}]  is same as Primary Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename this UK as it is same as PK name in this table"
   ),
   INDEX_NAME_TABLE_NAME("IXW01", "Index Name [{0}] is same as Table Name", "logWarning", "Warning", "Rename Index as it same as TableName"),
   DUPLICATE_IDX_NAME(
      "IXW02",
      "Index with the same name[{0}] is already present in the table [{1}]",
      "logWarning",
      "Warning",
      "Rename this index as it has duplicate name in this table"
   ),
   DUPLICATE_IDX_COLUMNS(
      "IXW03", "Index [{0}] for table [{1}]  has duplicate column {2}", "logWarning", "Warning", "Remove duplicate column {2} from this index"
   ),
   IDX_SAME_AS_PK(
      "IXW04",
      "Ignoring the index definition [{0}] for table [{1}] as it redefines the Primary Keys",
      "logWarning",
      "Warning",
      "Remove this Index as it redefines Primary key"
   ),
   IDX_SAME_AS_FK(
      "IXW05",
      "Ignoring the index definition [{0}] for table [{1}] as it redefines the Foreign Key [{2}]",
      "logWarning",
      "Warning",
      "Remove this Index as it redefines Foreign key"
   ),
   IDX_SAME_AS_UK(
      "IXW06",
      "Ignoring the index definition [{0}] for table [{1}] as it redefines the Unique Key [{2}]",
      "logWarning",
      "Warning",
      "Remove this Index as it redefines Unique key"
   ),
   DUP_IDXS(
      "IXW07",
      "Ignoring the index definition [{0}] for table [{1}] as it redefines the Index [{2}]",
      "logWarning",
      "Warning",
      "Remove this Index as it have duplicate index in this table"
   ),
   IDX_SIZE_NULL_OR_EMPTY(
      "IXE01",
      "Index size of Column [{0}.{1}] cannot be null or Empty",
      "IllegalArgumentException",
      "Exception",
      "Define the index-column-size for the column participating in this index"
   ),
   IDX_SIZE_GREATER_THAN_MAXLENGTH(
      "IXE02",
      "Column [{0}.{1}] cannot have index size [{2}] greater than actual size [{3}] of column for index[{4}]",
      "IllegalArgumentException",
      "Exception",
      "Define Index size less than Max Length of column"
   ),
   IDX_NAME_SAME_AS_COLUMN_NAME(
      "IXE03",
      "The index key name {0} is same as column name in the table {1}",
      "logWarning",
      "Exception",
      "Rename this index key constraint as its name is same as a column name in this table"
   ),
   IDX_NAME_SAME_AS_UK_NAME(
      "IXE04",
      "Index Name [{0}]  is same as Unique Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename this Index name as it same as UK name in this table"
   ),
   IDX_NAME_SAME_AS_PK_NAME(
      "IXE05",
      "Index Name [{0}]  is same as Primary Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename this Index name as it same as PK name in this table"
   ),
   IDX_NAME_SAME_AS_FK_NAME(
      "IXE06",
      "Index Name [{0}]  is same as Foreign Key Name for table [{1}]",
      "logWarning",
      "Exception",
      "Rename this Index name as it same as FK name in this table"
   ),
   CONSTRAINT_NAME_NULL(
      "COE01",
      "The constraintName cannot be null for table \"{0}\".",
      "IllegalArgumentException",
      "Exception",
      "Set the constraint name for this constraint in this table."
   ),
   CONSTRAINT_NAME_GREATER_THAN_DOBJ_LENGTH(
      "COE02",
      "The constraintName :: \"{0}\" of tableName :: \" {1} \" has [{2}] characters but it should not exceed {3}.",
      "IllegalArgumentException",
      "Exception",
      "The constraint name length should not exceed 60 for the table."
   ),
   CONSTRAINT_CANNOT_BE_CREATED_WITHOUT_COLUMNS(
      "COE03",
      "The constraint with name {0} cannot be created without columns.",
      "IllegalArgumentException",
      "Exception",
      "This constraint should be created with columns."
   ),
   UNKNOWN_COLUMN_IN_CONSTRAINT(
      "COE04",
      "UnKnown Column Name specified \"{0}\" in constraint \"{1} \" for table \"{2}\".",
      "IllegalArgumentException",
      "Exception",
      "Remove the unknown column(s) defined in the constraint."
   ),
   CONSTRAINT_COLUMN_PARTICIPATES_IN_BLOB(
      "COE05",
      "BLOB/TEXT dataType column \"{0}\".\"{1}\" cannot participate in constraint \"{2}\".",
      "IllegalArgumentException",
      "Exception",
      "The column participating in PK/FK/UK/Index should not have BLOB/SBLOB datatype"
   ),
   CONSTRAINT_COLUMN_PARTICIPATES_IN_CHAR_WITH_MAXLENGTH_GREATER_THAN_255(
      "COE06",
      "CHAR Column \"{0}\".\"{1}\" with max-size greater than 255 cannot be participate in  constraint \"{2}\".",
      "IllegalArgumentException",
      "Exception",
      "The CHAR/NCHAR column participating in PK/FK/UK/Index should not have maxlength greater than 255 or less than 0."
   );

   private final String validationCode;
   private final String message;
   private final String validationTypeForStartup;
   private final String validationTypeForDDEditor;
   private final String solution;

   private ValidationsCodeStore(String validationCode, String message, String validationTypeForStartup, String validationTypeForDDEditor, String solution) {
      this.validationCode = validationCode;
      this.message = message;
      this.validationTypeForStartup = validationTypeForStartup;
      this.validationTypeForDDEditor = validationTypeForDDEditor;
      this.solution = solution;
   }

   public String getValidationCode() {
      return this.validationCode;
   }

   public String getMessage() {
      return this.message;
   }

   public String getValidationTypeForStartup() {
      return this.validationTypeForStartup;
   }

   public String getValidationTypeForDDEditor() {
      return this.validationTypeForDDEditor;
   }

   public String getSolution() {
      return this.solution;
   }
}
