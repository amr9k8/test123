package com.adventnet.db.persistence.metadata.parser;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.List;
import java.util.logging.Logger;
import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

public class ParserUtil {
   private static final Logger OUT = Logger.getLogger(ParserUtil.class.getName());

   private ParserUtil() {
   }

   public static String getAttribute(Element el, String attName) {
      NamedNodeMap attrs = el.getAttributes();
      Attr nameAttr = (Attr)attrs.getNamedItem("name");
      return nameAttr != null ? nameAttr.getValue() : null;
   }

   public static String getTextValue(Element el, String tagName) {
      NodeList list = el.getElementsByTagName(tagName);
      if (list.getLength() != 0) {
         Element element = (Element)list.item(0);
         return getTextNodeVal(element);
      } else {
         return null;
      }
   }

   public static String getTextNodeVal(Element element) {
      String nodeVal = null;
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 3) {
            Text tNode = (Text)node;
            nodeVal = tNode.getData();
         }
      }

      return nodeVal;
   }

   static boolean getTextNodeValAsBoolean(Element element) {
      String textNodeStr = getTextNodeVal(element);
      return textNodeStr != null && textNodeStr.trim().equalsIgnoreCase("true");
   }

   static int getTextNodeValAsInt(Element element) {
      String textNodeStr = getTextNodeVal(element);
      return textNodeStr == null ? 0 : Integer.parseInt(textNodeStr.trim());
   }

   public static void validateFK(TableDefinition parent, TableDefinition child, ForeignKeyDefinition fkdef, List<ColumnDefinition> newColumns) {
      if (!child.isTemplate() && parent.isTemplate()) {
         throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.NON_TEMPLATE_TABLE_REFERS_TEMPLATE_TABLE, fkdef));
      } else {
         String fkName = fkdef.getName();
         if (fkName == null) {
            throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.FK_NAME_NULL, child.getTableName()));
         } else if (fkName.length() > 60) {
            throw new IllegalArgumentException(
               getFormattedMessage(ValidationsCodeStore.FK_NAME_EXCEEDS_DB_CONSTRAINT_LENGTH, fkName, fkName.length(), 60, child.getTableName())
            );
         } else {
            List<ForeignKeyColumnDefinition> fkcols = fkdef.getForeignKeyColumns();
            if (fkcols.isEmpty()) {
               throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.FK_CONTAINS_NO_COLUMNS, fkdef.getName(), parent.getTableName()));
            } else {
               ColumnDefinition parentColumn = null;
               ColumnDefinition childColumn = null;

               for (ForeignKeyColumnDefinition fkcol : fkcols) {
                  parentColumn = parent.getColumnDefinitionByName(fkcol.getReferencedColumnDefinition().getColumnName());
                  childColumn = child.getColumnDefinitionByName(fkcol.getLocalColumnDefinition().getColumnName());
                  if (parentColumn == null) {
                     throw new IllegalArgumentException(
                        getFormattedMessage(
                           ValidationsCodeStore.PARENT_COLUMN_DOESNT_EXIST,
                           parent.getTableName(),
                           fkcol.getReferencedColumnDefinition().getColumnName(),
                           fkName
                        )
                     );
                  }

                  if (childColumn == null && newColumns != null) {
                     for (ColumnDefinition cd : newColumns) {
                        if (cd.getColumnName().equals(fkcol.getLocalColumnDefinition().getColumnName())) {
                           childColumn = cd;
                           break;
                        }
                     }
                  }

                  if (childColumn == null) {
                     throw new IllegalArgumentException(
                        getFormattedMessage(
                           ValidationsCodeStore.CHILD_COLUMN_DOESNT_EXISTS, child.getTableName(), fkcol.getLocalColumnDefinition().getColumnName(), fkName
                        )
                     );
                  }

                  if (!childColumn.getDataType().equals(parentColumn.getDataType())) {
                     if (DataTypeUtil.isUDT(parentColumn.getDataType())) {
                        if (!DataTypeManager.getDataTypeDefinition(parentColumn.getDataType()).getMeta().isReferenceable()) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(ValidationsCodeStore.PARENT_DATATYPE_NOT_REFERENCEABLE, parentColumn.getDataType())
                           );
                        }

                        if (null == DataTypeManager.getDataTypeDefinition(parentColumn.getDataType()).getMeta().referenceableTypes()
                           || !DataTypeManager.getDataTypeDefinition(parentColumn.getDataType())
                              .getMeta()
                              .referenceableTypes()
                              .contains(childColumn.getDataType())) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(
                                 ValidationsCodeStore.CHILD_DATATYPE_CANNOT_BE_REFERENCED_FOR_PARENT_DATATYPE,
                                 childColumn.getDataType(),
                                 parentColumn.getDataType()
                              )
                           );
                        }
                     } else {
                        if (!DataTypeUtil.isUDT(childColumn.getDataType())) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(
                                 ValidationsCodeStore.PARENT_CHILD_COLUMN_DIFFERENT_DATATYPES,
                                 parentColumn.getTableName(),
                                 parentColumn.getColumnName(),
                                 parentColumn.getDataType(),
                                 childColumn.getTableName(),
                                 childColumn.getColumnName(),
                                 childColumn.getDataType(),
                                 fkName
                              )
                           );
                        }

                        if (!DataTypeManager.getDataTypeDefinition(childColumn.getDataType()).getMeta().isReferenceable()) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(ValidationsCodeStore.CHILD_DATATYPE_NOT_REFERENCEABLE, childColumn.getDataType())
                           );
                        }

                        if (null == DataTypeManager.getDataTypeDefinition(childColumn.getDataType()).getMeta().referenceableTypes()
                           || !DataTypeManager.getDataTypeDefinition(childColumn.getDataType())
                              .getMeta()
                              .referenceableTypes()
                              .contains(parentColumn.getDataType())) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(
                                 ValidationsCodeStore.CHILD_DATATYPE_CANNOT_BE_REFERENCED_FOR_PARENT_DATATYPE,
                                 childColumn.getDataType(),
                                 parentColumn.getDataType()
                              )
                           );
                        }
                     }
                  }

                  if (!childColumn.getDataType().equals("BLOB") && !childColumn.getDataType().equals("SBLOB") && !childColumn.getDataType().equals("SCHAR")) {
                     if (!childColumn.getDataType().equals("CHAR") && !childColumn.getDataType().equals("NCHAR")) {
                        continue;
                     }

                     if (childColumn.getMaxLength() >= 0 && childColumn.getMaxLength() <= 255) {
                        if (childColumn.getMaxLength() != parentColumn.getMaxLength()) {
                           throw new IllegalArgumentException(
                              getFormattedMessage(
                                 ValidationsCodeStore.CHILD_PARENT_COLUMNS_HAVE_DIFFERENT_MAXLENGTHS,
                                 parentColumn.getTableName(),
                                 parentColumn.getColumnName(),
                                 parentColumn.getMaxLength(),
                                 childColumn.getTableName(),
                                 childColumn.getColumnName(),
                                 childColumn.getMaxLength(),
                                 fkName
                              )
                           );
                        }
                        continue;
                     }

                     throw new IllegalArgumentException(
                        getFormattedMessage(
                           ValidationsCodeStore.CHAR_COLUMN_MAX_SIZE_GREATER_THAN_255_IN_FK,
                           childColumn.getTableName(),
                           childColumn.getColumnName(),
                           childColumn.getMaxLength(),
                           fkName
                        )
                     );
                  }

                  throw new IllegalArgumentException(
                     getFormattedMessage(
                        ValidationsCodeStore.BLOB_COLUMN_IN_FK, childColumn.getDataType(), childColumn.getTableName(), childColumn.getColumnName(), fkName
                     )
                  );
               }

               List<String> fkrefCols = fkdef.getFkRefColumns();
               boolean unique = parent.getPrimaryKey().getColumnList().equals(fkrefCols);
               if (!unique && parent.getUniqueKeys() != null) {
                  for (UniqueKeyDefinition ukdef : parent.getUniqueKeys()) {
                     if (unique = ukdef.getColumns().equals(fkrefCols)) {
                        break;
                     }
                  }
               }

               if (!unique) {
                  throw new IllegalArgumentException(
                     getFormattedMessage(ValidationsCodeStore.PARENT_CHILD_COLUMNS_ARE_NOT_UNIQUE, fkrefCols, fkName, child.getTableName())
                  );
               } else {
                  return;
               }
            }
         }
      }
   }

   public static void validatePrimaryKey(TableDefinition td, PrimaryKeyDefinition pkDef, List<ColumnDefinition> newColumns) {
      validateKeyDetails(td, pkDef.getName(), pkDef.getColumnList(), newColumns);
   }

   public static void validateIndexDefinition(TableDefinition td, IndexDefinition idxDef, List<ColumnDefinition> newColumns) {
      validateKeyDetails(td, idxDef.getName(), idxDef.getColumns(), newColumns);
   }

   public static void validateUniqueKey(TableDefinition td, UniqueKeyDefinition ukDef, List<ColumnDefinition> newColumns) {
      validateKeyDetails(td, ukDef.getName(), ukDef.getColumns(), newColumns);
   }

   private static void validateKeyDetails(TableDefinition td, String name, List<String> columnNames, List<ColumnDefinition> newColumns) {
      String tableName = td.getTableName();
      if (name != null && name.trim().length() != 0) {
         if (name.length() > 60) {
            throw new IllegalArgumentException(
               getFormattedMessage(ValidationsCodeStore.CONSTRAINT_NAME_GREATER_THAN_DOBJ_LENGTH, name, tableName, name.length(), 60)
            );
         } else if (columnNames.isEmpty()) {
            throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.CONSTRAINT_CANNOT_BE_CREATED_WITHOUT_COLUMNS, name));
         } else {
            for (String columnName : columnNames) {
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               if (cd == null && newColumns != null) {
                  for (ColumnDefinition colDef : newColumns) {
                     if (colDef.getColumnName().equals(columnName)) {
                        cd = colDef;
                        break;
                     }
                  }
               }

               if (cd == null) {
                  throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.UNKNOWN_COLUMN_IN_CONSTRAINT, columnName, name, tableName));
               }

               String dataType = cd.getDataType();
               if (dataType.equals("BLOB") || dataType.equals("SBLOB") || dataType.equals("SCHAR")) {
                  throw new IllegalArgumentException(
                     getFormattedMessage(ValidationsCodeStore.CONSTRAINT_COLUMN_PARTICIPATES_IN_BLOB, tableName, columnName, name)
                  );
               }

               if ((dataType.equals("CHAR") || dataType.equals("NCHAR")) && cd.getMaxLength() > 255) {
                  throw new IllegalArgumentException(
                     getFormattedMessage(
                        ValidationsCodeStore.CONSTRAINT_COLUMN_PARTICIPATES_IN_CHAR_WITH_MAXLENGTH_GREATER_THAN_255, tableName, cd.getColumnName(), name
                     )
                  );
               }
            }
         }
      } else {
         throw new IllegalArgumentException(getFormattedMessage(ValidationsCodeStore.CONSTRAINT_NAME_NULL, tableName));
      }
   }

   private static String getFormattedMessage(ValidationsCodeStore constraintCode, Object... messageArguments) {
      String formattedMessage = "";
      if (constraintCode != null) {
         formattedMessage = constraintCode.getValidationCode() + ":" + constraintCode.getMessage();
         formattedMessage = MessageFormat.format(formattedMessage, messageArguments);
      }

      return formattedMessage;
   }

   public static ConfTree parseExtendedDDConfTree(File file) {
      if (file.exists()) {
         try {
            return ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(file.getPath())).build();
         } catch (Exception var2) {
            OUT.severe("Error occurred while constructing conftree from extended-dd.conf, Hence extended values will be skipped");
            return null;
         }
      } else {
         OUT.info("file " + file.getPath() + " does not exist.. hence returning null");
         return null;
      }
   }
}
