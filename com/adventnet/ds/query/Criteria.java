package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Stack;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Criteria implements Externalizable, Cloneable {
   private static final long serialVersionUID = -1975632235835568619L;
   private static final Logger OUT = Logger.getLogger(Criteria.class.getName());
   public static final String AND = " AND ";
   public static final String OR = " OR ";
   private String operator = null;
   private Criteria leftCriteria = null;
   private Criteria rightCriteria = null;
   private Criteria.Criterion criterion = null;
   private boolean negated = false;
   private static boolean userDefinedCaseSensitiveFlag = PersistenceInitializer.getConfigurationValue("CaseSensitiveInCriteria") == null
      ? true
      : !PersistenceInitializer.getConfigurationValue("CaseSensitiveInCriteria").equalsIgnoreCase("false");
   private boolean treatNullAsValue = false;
   private boolean validate = true;
   int hashCode = -1;

   public Criteria() {
   }

   public Criteria(Column column, Object value, int comparator) {
      this(column, value, comparator, userDefinedCaseSensitiveFlag);
   }

   public Criteria(Column column, Object value, int comparator, boolean caseSensitive) {
      this.criterion = new Criteria.Criterion(column, value, comparator, caseSensitive);
   }

   public Criteria(Column column, int comparator) {
      this(column, null, comparator, userDefinedCaseSensitiveFlag);
   }

   public void treatNullAsValue(boolean nullAsValue) {
      this.treatNullAsValue = nullAsValue;
   }

   public boolean isNullTreatedAsValue() {
      return this.treatNullAsValue;
   }

   public void validateInput() {
      if (this.validate) {
         if (this.leftCriteria == null && this.rightCriteria == null) {
            this.criterion.validateInput();
         } else {
            this.leftCriteria.validateInput();
            this.rightCriteria.validateInput();
         }

         this.validate = false;
      }
   }

   /** @deprecated */
   public boolean matches(Properties properties) {
      this.validateInput();
      boolean result = false;
      if (this.criterion != null) {
         result = this.criterion.matches(properties);
      } else {
         boolean leftResult = this.leftCriteria.matches(properties);
         boolean rightResult = this.rightCriteria.matches(properties);
         if (" AND ".equalsIgnoreCase(this.operator)) {
            result = leftResult && rightResult;
         } else {
            result = leftResult || rightResult;
         }
      }

      if (this.negated) {
         result = !result;
      }

      return result;
   }

   public boolean matches(Map map) {
      this.validateInput();
      boolean result = false;
      if (this.criterion != null) {
         result = this.criterion.matches(map, this.treatNullAsValue);
      } else {
         boolean leftResult = this.leftCriteria.matches(map);
         boolean rightResult = this.rightCriteria.matches(map);
         if (" AND ".equalsIgnoreCase(this.operator)) {
            result = leftResult && rightResult;
         } else {
            result = leftResult || rightResult;
         }
      }

      if (this.negated) {
         result = !result;
      }

      return result;
   }

   public boolean matches(Row row) {
      this.validateInput();
      boolean result = false;
      if (this.criterion != null) {
         result = this.criterion.matches(row, this.treatNullAsValue);
      } else if (" AND ".equalsIgnoreCase(this.operator)) {
         result = this.leftCriteria.matches(row) && this.rightCriteria.matches(row);
      } else {
         result = this.leftCriteria.matches(row) || this.rightCriteria.matches(row);
      }

      if (this.negated) {
         result = !result;
      }

      return result;
   }

   public Criteria and(Column column, Object value, int comparator) {
      return this.and(new Criteria(column, value, comparator, userDefinedCaseSensitiveFlag));
   }

   public Criteria and(Column column, Object value, int comparator, boolean caseSensitive) {
      return this.and(new Criteria(column, value, comparator, caseSensitive));
   }

   public Criteria and(Criteria criteria) {
      if (null == criteria) {
         OUT.fine("Passed criteria is null, hence returning left criteria alone!");
         return this;
      } else {
         Criteria newCriteria = new Criteria();
         newCriteria.leftCriteria = this;
         newCriteria.rightCriteria = criteria;
         newCriteria.operator = " AND ";
         return newCriteria;
      }
   }

   public Criteria or(Column column, Object value, int comparator) {
      return this.or(new Criteria(column, value, comparator, userDefinedCaseSensitiveFlag));
   }

   public Criteria or(Column column, Object value, int comparator, boolean caseSensitive) {
      return this.or(new Criteria(column, value, comparator, caseSensitive));
   }

   public Criteria or(Criteria criteria) {
      if (null == criteria) {
         OUT.fine("Passed criteria is null, hence returning left criteria alone!");
         return this;
      } else {
         Criteria newCriteria = new Criteria();
         newCriteria.leftCriteria = this;
         newCriteria.rightCriteria = criteria;
         newCriteria.operator = " OR ";
         return newCriteria;
      }
   }

   public Criteria negate() {
      Criteria modified = (Criteria)this.clone();
      modified.negated = !this.negated;
      return modified;
   }

   public boolean isNegate() {
      return this.negated;
   }

   public Criteria getLeftCriteria() {
      return this.leftCriteria;
   }

   public Criteria getRightCriteria() {
      return this.rightCriteria;
   }

   public Column getColumn() {
      return this.criterion != null ? this.criterion.column : null;
   }

   public Object getValue() {
      return this.criterion != null ? this.criterion.value : null;
   }

   public boolean containsTemplateValues() {
      if (this.criterion != null) {
         return this.criterion.value instanceof String && this.criterion.value.toString().indexOf("${") != -1;
      } else {
         boolean returnVal = this.leftCriteria.containsTemplateValues();
         return returnVal ? true : this.rightCriteria.containsTemplateValues();
      }
   }

   public boolean isCaseSensitive() {
      boolean result = true;
      if (this.criterion != null) {
         result = this.criterion.caseSensitive;
      }

      return result;
   }

   public int getComparator() {
      return this.criterion != null ? this.criterion.comparator : -1;
   }

   public String getOperator() {
      return this.operator;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff = this.getStringBuffer(buff);
      return buff.toString();
   }

   protected StringBuffer getStringBuffer(StringBuffer buff) {
      if (this.negated) {
         buff.append(" NOT ");
      }

      buff.append("(");
      if (this.criterion != null) {
         buff.append(this.criterion.toString());
      } else if (this.leftCriteria != null) {
         this.leftCriteria.getStringBuffer(buff);
      }

      if (this.rightCriteria != null) {
         buff.append(this.operator);
         this.rightCriteria.getStringBuffer(buff);
      }

      buff.append(")");
      return buff;
   }

   @Override
   public Object clone() {
      Criteria newCriteria = null;
      Criteria leftCriteria = null;
      Criteria rightCriteria = null;
      leftCriteria = this.getLeftCriteria();
      if (leftCriteria != null) {
         rightCriteria = this.getRightCriteria();
         newCriteria = (Criteria)leftCriteria.clone();
         if (rightCriteria != null) {
            Criteria newRightCriteria = (Criteria)rightCriteria.clone();
            if (" AND ".equals(this.getOperator())) {
               newCriteria = newCriteria.and(newRightCriteria);
            } else {
               newCriteria = newCriteria.or(newRightCriteria);
            }

            newCriteria.negated = this.negated;
         }

         newCriteria.treatNullAsValue = this.treatNullAsValue;
         return newCriteria;
      } else {
         Column column = this.getColumn();
         Column newColumn = (Column)column.clone();
         if (null != this.getValue() && this.getValue() instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)((DerivedColumn)this.getValue()).clone();
            newCriteria = new Criteria(newColumn, dc, this.getComparator(), this.isCaseSensitive());
         } else {
            newCriteria = new Criteria(newColumn, this.getValue(), this.getComparator(), this.isCaseSensitive());
         }

         newCriteria.negated = this.negated;
         newCriteria.treatNullAsValue = this.treatNullAsValue;
         return newCriteria;
      }
   }

   /** @deprecated */
   public Criteria(String criteriaString) {
      this(criteriaString, true);
   }

   /** @deprecated */
   public Criteria(String criteriaString, boolean caseSensitive) {
      Criteria criteria = getCriteria(criteriaString, caseSensitive);
      this.operator = criteria.getOperator();
      this.leftCriteria = criteria.getLeftCriteria();
      this.rightCriteria = criteria.getRightCriteria();
      this.criterion = criteria.criterion;
   }

   private static Criteria getCriteria(String sqlString, boolean caseSensitive) {
      Stack stack = new Stack();
      StringTokenizer tokenizer = new StringTokenizer(sqlString, "()", true);

      while (tokenizer.hasMoreTokens()) {
         String token = tokenizer.nextToken().trim();
         if (token.equals("(")) {
            stack.push("(");
         } else if (token.equals(")")) {
            matchLeftParanthesis(stack);
         } else if (!token.equalsIgnoreCase("AND") && !token.equalsIgnoreCase("OR")) {
            if (!token.equals("")) {
               StringBuffer stringFormed = new StringBuffer();
               stringFormed.append(token);
               int closeBracesNeeded = 1;

               while (closeBracesNeeded > 0) {
                  String tk = tokenizer.nextToken();
                  if (tk.equals(")")) {
                     closeBracesNeeded--;
                  } else if (tk.equals("(")) {
                     closeBracesNeeded++;
                  } else {
                     stringFormed.append(" ").append(tk);
                  }
               }

               Criteria criteria = formRelationalCriteria(stringFormed.toString(), caseSensitive);
               stack.push(criteria);
               matchLeftParanthesis(stack);
            }
         } else {
            stack.push(token);
         }
      }

      return (Criteria)stack.pop();
   }

   private static Criteria formRelationalCriteria(String token, boolean caseSensitive) {
      StringTokenizer tokenizer = new StringTokenizer(token);
      int countTokens = tokenizer.countTokens();
      int currentToken = 0;
      String columnName = tokenizer.nextToken();
      currentToken++;
      String relationalOperator = tokenizer.nextToken();
      currentToken++;
      if (relationalOperator.equals("NOT")) {
         relationalOperator = relationalOperator + " " + tokenizer.nextToken();
         currentToken++;
      }

      String value;
      for (value = null; currentToken < countTokens; currentToken++) {
         if (value == null) {
            value = tokenizer.nextToken();
         } else {
            value = value + " " + tokenizer.nextToken();
         }
      }

      String[] value1 = null;
      int comparator = getComparator(relationalOperator.trim());
      if (comparator != 8 && comparator != 9) {
         if (value.charAt(0) == '\'' && value.charAt(value.length() - 1) == '\'') {
            value = value.substring(1, value.length() - 1);
         }
      } else {
         StringTokenizer valueTokenizer = new StringTokenizer(value, "',");
         ArrayList list = new ArrayList();

         while (valueTokenizer.hasMoreTokens()) {
            String valueToken = valueTokenizer.nextToken();
            list.add(valueToken);
         }

         value1 = new String[list.size()];
         value1 = list.toArray(value1);
      }

      Column column = null;
      int index = columnName.indexOf(".");
      if (index != -1) {
         column = Column.getColumn(columnName.substring(0, index), columnName.substring(index + 1));
      } else {
         column = null;
      }

      Criteria returnCriteria = null;
      if (comparator != 8 && comparator != 9) {
         returnCriteria = new Criteria(column, value, comparator, caseSensitive);
      } else {
         returnCriteria = new Criteria(column, value1, comparator, caseSensitive);
      }

      return returnCriteria;
   }

   private static Criteria formLogicalCriteria(Criteria left, Criteria right, String operator) {
      if (left == null) {
         return right;
      } else {
         if (operator.equalsIgnoreCase("AND")) {
            left = left.and(right);
         } else if (operator.equalsIgnoreCase("OR")) {
            left = left.or(right);
         } else {
            OUT.log(Level.WARNING, "Cannot handle this operator : {0}", operator);
         }

         return left;
      }
   }

   private static void matchLeftParanthesis(Stack stack) {
      Criteria left = null;
      String operator = null;
      Criteria right = null;

      for (Object obj = stack.pop(); !obj.equals("("); obj = stack.pop()) {
         if (obj instanceof Criteria) {
            if (right == null) {
               right = (Criteria)obj;
            } else {
               left = (Criteria)obj;
            }
         } else {
            operator = (String)obj;
         }
      }

      Criteria cr = formLogicalCriteria(left, right, operator);
      stack.push(cr);
   }

   private static int getComparator(String relationalOperator) {
      if (relationalOperator.equals("=")) {
         return 0;
      } else if (relationalOperator.equals("!=")) {
         return 1;
      } else if (relationalOperator.equals("LIKE")) {
         return 2;
      } else if (relationalOperator.equals("NOT LIKE")) {
         return 3;
      } else if (relationalOperator.equals(">=")) {
         return 4;
      } else if (relationalOperator.equals(">")) {
         return 5;
      } else if (relationalOperator.equals("<=")) {
         return 6;
      } else if (relationalOperator.equals("<")) {
         return 7;
      } else if (relationalOperator.equals("IN")) {
         return 8;
      } else if (relationalOperator.equals("NOT IN")) {
         return 9;
      } else if (relationalOperator.equals("EXISTS")) {
         return 24;
      } else {
         return relationalOperator.equals("NOT EXISTS") ? 25 : -1;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = QueryUtil.hashCode(this.operator)
            + (this.negated ? 1 : 0)
            + QueryUtil.hashCode(this.leftCriteria)
            + QueryUtil.hashCode(this.rightCriteria)
            + QueryUtil.hashCode(this.criterion);
      }

      return this.hashCode;
   }

   @Override
   public boolean equals(Object object) {
      if (object == null) {
         return false;
      } else if (this == object) {
         return true;
      } else if (!(object instanceof Criteria)) {
         return false;
      } else {
         Criteria passedCriteria = (Criteria)object;
         boolean equals = false;
         equals = this.negated == passedCriteria.negated;
         if (!equals) {
            return false;
         } else {
            equals = this.equals(this.operator, passedCriteria.operator);
            if (!equals) {
               return false;
            } else {
               equals = this.equals(this.criterion, passedCriteria.criterion);
               if (!equals) {
                  return false;
               } else {
                  equals = this.equals(this.leftCriteria, passedCriteria.leftCriteria);
                  return !equals ? false : this.equals(this.rightCriteria, passedCriteria.rightCriteria);
               }
            }
         }
      }
   }

   private boolean equals(Object o1, Object o2) {
      if (o1 == o2) {
         return true;
      } else {
         return o1 != null && o2 != null ? o1.equals(o2) : false;
      }
   }

   public void transformValue() {
      if (this.criterion != null) {
         this.criterion.transformValue();
      }
   }

   public void transformValueAsTypeSpecific() {
      if (this.criterion != null) {
         this.criterion.transformValueAsTypeSpecific();
      }
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      if (this.operator != null) {
         out.writeUTF(this.operator);
      } else {
         out.writeUTF("");
      }

      if (this.leftCriteria == null) {
         out.writeUTF("LTNULL");
      } else {
         out.writeUTF("LTNOTNULL");
         this.leftCriteria.writeExternal(out);
      }

      if (this.rightCriteria == null) {
         out.writeUTF("RTNULL");
      } else {
         out.writeUTF("RTNOTNULL");
         this.rightCriteria.writeExternal(out);
      }

      if (this.criterion == null) {
         out.writeUTF("CRITERION_NULL");
      } else {
         out.writeUTF("CRITERION_NOT_NULL");
         this.criterion.writeExternal(out);
      }

      out.writeBoolean(this.negated);
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      this.operator = in.readUTF();
      if (this.operator.trim().length() == 0) {
         this.operator = null;
      }

      String ltNull = in.readUTF();
      if (ltNull.equals("LTNULL")) {
         this.leftCriteria = null;
      } else {
         this.leftCriteria = new Criteria();
         this.leftCriteria.readExternal(in);
      }

      String rtNull = in.readUTF();
      if (rtNull.equals("RTNULL")) {
         this.rightCriteria = null;
      } else {
         this.rightCriteria = new Criteria();
         this.rightCriteria.readExternal(in);
      }

      String criterionNull = in.readUTF();
      if (criterionNull.equals("CRITERION_NULL")) {
         this.criterion = null;
      } else {
         this.criterion = new Criteria.Criterion();
         this.criterion.readExternal(in);
      }

      this.negated = in.readBoolean();
   }

   private boolean isCriteriaTemplate(String template) {
      return template.startsWith("${") && template.endsWith("}");
   }

   Criteria.Criterion getCriterion() {
      return this.criterion;
   }

   void setLeftCriteria(Criteria leftCriteria) {
      this.leftCriteria = leftCriteria;
   }

   void setOperator(String operator) {
      this.operator = operator;
   }

   void setRightCriteria(Criteria rightCriteria) {
      this.rightCriteria = rightCriteria;
   }

   void setCriterion(Column column, Object value, int comparator, boolean caseSensitive) {
      this.criterion = new Criteria.Criterion(column, value, comparator, caseSensitive);
   }

   class Criterion implements Externalizable {
      private Column column;
      private Object value;
      private int comparator;
      private boolean caseSensitive = true;
      private boolean isPatternValidated = false;
      private boolean isInputValidated = false;
      private boolean isInputTransformedForMatches = false;
      int hashCode = -1;
      private List<Pattern> convertedGlobToRegExList = null;
      private String convertedGlobToRegEx = "";
      private Pattern pattern = null;
      private Matcher matcher = null;

      Criterion() {
      }

      private boolean isStringArray(Object[] arr) {
         for (Object val : arr) {
            if (!(val instanceof String)) {
               return false;
            }
         }

         return true;
      }

      Criterion(Column column, Object value, int comparator, boolean caseSensitive) {
         if (column == null) {
            throw new IllegalArgumentException("Column can not be null");
         } else {
            if (comparator == 24 || comparator == 25) {
               if (value != null) {
                  throw new IllegalArgumentException("Value must be null for EXISTS and NOT EXISTS operator");
               }

               if (!(column instanceof DerivedColumn)) {
                  throw new IllegalArgumentException("Column must be derived column for EXISTS and NOT EXISTS operator");
               }
            }

            this.column = column;
            this.value = value;
            if ((value instanceof String[] || value instanceof Object[] && this.isStringArray((Object[])value)) && !caseSensitive) {
               Object[] givenValues = (Object[])this.value;
               String[] newValues = new String[givenValues.length];

               for (int index = 0; index < givenValues.length; index++) {
                  newValues[index] = givenValues[index] == null ? null : ((String)givenValues[index]).toUpperCase(Locale.ENGLISH);
               }
            }

            this.comparator = comparator;
            this.caseSensitive = caseSensitive;
         }
      }

      private void validateValueType(Object value) {
         try {
            if (!(value instanceof String) || this.comparator != 2 && this.comparator != 3 || !((String)value).contains("*") && !((String)value).contains("?")) {
               if (this.column.getDataType() != null) {
                  MetaDataUtil.validate(value, this.column.getDataType());
               } else {
                  MetaDataUtil.validate(value, this.column.getType());
               }
            }
         } catch (MetaDataException var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      }

      private void validateInput() {
         if (!Criteria.this.isCriteriaTemplate(String.valueOf(this.value)) && !(this.value instanceof QueryConstants.PreparedStmtConstRepr)) {
            Column c = null;
            int columnType = this.column.getType();
            String datatype = this.column.getDataType();
            if (DataTypeUtil.isEDT(columnType)) {
               datatype = DataTypeManager.getDataTypeDefinition(columnType).getBaseType();
               columnType = DataTypeUtil.getJavaSQLType(datatype);
            }

            if (this.value instanceof Column) {
               c = (Column)this.value;
               if (DataTypeUtil.isUDT(c.getDataType())) {
                  if (DataTypeManager.getDataTypeDefinition(c.getDataType()).getMeta() == null) {
                     throw new IllegalArgumentException(
                        "DataTypeMetaInfo is not defined for type :: " + DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getDataType()
                     );
                  }

                  DataTypeManager.getDataTypeDefinition(c.getDataType())
                     .getMeta()
                     .validateCriteriaInput(this.column, this.value, this.comparator, this.caseSensitive);
               } else if (!DataTypeUtil.isUDT(this.column.getDataType()) && c.getType() != this.column.getType()) {
                  throw new IllegalArgumentException(
                     "Both the Column :: " + this.column + " and valueColumn :: " + c + " should be of same type in the criteria :: " + this
                  );
               }

               if (columnType == 2004 || c.getType() == 2004) {
                  throw new IllegalArgumentException("BLOB/SBLOB is not supported in Criteria for column :: " + this.column);
               } else if (this.comparator != 14 && this.comparator != 15) {
                  this.isInputValidated = true;
               } else {
                  throw new IllegalArgumentException("Comparator cannot be BETWEEN/NOT_BETWEEN when both comparison arguments are instance of Column");
               }
            } else if (columnType == 2004) {
               throw new IllegalArgumentException("BLOB/SBLOB is not supported in Criteria for column :: " + this.column);
            } else {
               if (!this.isInputTransformedForMatches) {
                  this.transformValueForMatches();
               }

               if (!(this.value instanceof UniqueValueHolder) && !(this.value instanceof UniqueValueHolder[]) || this.column.getType() != -5) {
                  if (columnType != 16
                     || this.value instanceof Boolean
                     || this.value instanceof boolean[]
                     || this.value instanceof Boolean[]
                     || this.value instanceof String[]
                     || this.value == null && (this.comparator == 0 || this.comparator == 1)) {
                     if (this.comparator != 8 && this.comparator != 9) {
                        if (this.comparator != 14 && this.comparator != 15) {
                           if (this.value instanceof Object[]) {
                              for (int i = 0; i < ((Object[])((Object[])this.value)).length; i++) {
                                 this.validateValueType(((Object[])this.value)[i]);
                              }
                           } else {
                              this.validateValueType(this.value);
                           }
                        } else {
                           if (this.value == null) {
                              throw new IllegalArgumentException(
                                 "Null value cannot be set in the criteria when the comparator is BETWEEN/NOT_BETWEEN :: [" + this + "]"
                              );
                           }

                           if (!this.value.getClass().isArray()) {
                              throw new IllegalArgumentException("Respective Object[] should be set when the comparator is BETWEEN/NOT_BETWEEN");
                           }

                           if (Array.getLength(this.value) != 2) {
                              throw new IllegalArgumentException("The value array should contain only 2 inputs for the BETWEEN / NOT_BETWEEN comparators");
                           }

                           switch (columnType) {
                              case -5:
                                 if (this.value instanceof long[]) {
                                    long[] v = (long[])this.value;
                                    Long[] l = new Long[]{v[0], v[1]};
                                    this.value = l;
                                 }
                                 break;
                              case 4:
                                 if (this.value instanceof int[]) {
                                    int[] v = (int[])this.value;
                                    Integer[] i = new Integer[]{v[0], v[1]};
                                    this.value = i;
                                 }
                                 break;
                              case 6:
                                 if (this.value instanceof float[]) {
                                    float[] v = (float[])this.value;
                                    Float[] f = new Float[]{v[0], v[1]};
                                    Criteria.OUT
                                       .log(Level.INFO, "0th value :: v :: {0}, f :: {1}", new Object[]{Arrays.toString(v), Arrays.toString((Object[])f)});
                                    Criteria.OUT.log(Level.INFO, "v :: " + v[0] + ", " + v[1] + ", f :: " + f[0] + ", " + f[1]);
                                    this.value = f;
                                 }
                                 break;
                              case 8:
                                 if (this.value instanceof double[]) {
                                    double[] v = (double[])this.value;
                                    Double[] d = new Double[]{v[0], v[1]};
                                    this.value = d;
                                 }
                           }

                           this.value = ((Object[])this.value).clone();
                           Arrays.sort((Object[])this.value);

                           try {
                              if (this.column.getDataType() != null) {
                                 MetaDataUtil.validateArray((Object[])this.value, this.column.getDataType());
                              } else {
                                 MetaDataUtil.validateArray((Object[])this.value, this.column.getType());
                              }
                           } catch (MetaDataException var8) {
                              throw new IllegalArgumentException(var8.getMessage(), var8);
                           }
                        }
                     } else {
                        if (this.value == null) {
                           throw new IllegalArgumentException("Null value cannot be set in the criteria when the comparator is IN/NOT_IN :: [" + this + "]");
                        }

                        if (columnType == 12) {
                           if (!(this.value instanceof Object[])) {
                              throw new IllegalArgumentException(
                                 "The criteria value for a CHAR column with a IN/NOT_IN comparator should be of instance Object[]/String[], but here it is "
                                    + this.value.getClass().getName()
                              );
                           }

                           for (Object obj : (Object[])((Object[])this.value).clone()) {
                              if (obj != null && !(obj instanceof String)) {
                                 throw new IllegalArgumentException(
                                    "The criteria value for a CHAR column with a IN/NOT_IN comparator can be of instance Object[], but should contain only String values. But here it is "
                                       + (null != obj ? obj.getClass().getName() : null)
                                 );
                              }
                           }

                           if (!this.caseSensitive) {
                              Object[] oldValues = (Object[])this.value;
                              String[] newValues = new String[oldValues.length];

                              for (int i = 0; i < oldValues.length; i++) {
                                 if (oldValues[i] != null) {
                                    newValues[i] = ((String)oldValues[i]).toUpperCase(Locale.ENGLISH);
                                 }
                              }

                              this.value = newValues;
                           }
                        }

                        if (this.value instanceof long[]) {
                           this.value = ((long[])this.value).clone();
                           Arrays.sort((long[])this.value);
                        } else if (this.value instanceof int[]) {
                           this.value = ((int[])this.value).clone();
                           Arrays.sort((int[])this.value);
                        } else if (this.value instanceof double[]) {
                           this.value = ((double[])this.value).clone();
                           Arrays.sort((double[])this.value);
                        } else if (this.value instanceof float[]) {
                           this.value = ((float[])this.value).clone();
                           Arrays.sort((float[])this.value);
                        } else if (this.value instanceof Integer[]) {
                           this.value = ((Integer[])this.value).clone();
                           Arrays.sort((Integer[])this.value, Comparator.nullsFirst(Comparator.naturalOrder()));
                        } else if (this.value instanceof Long[]) {
                           this.value = ((Long[])this.value).clone();
                           Arrays.sort((Long[])this.value, Comparator.nullsFirst(Comparator.naturalOrder()));
                        } else if (this.value instanceof Double[]) {
                           this.value = ((Double[])this.value).clone();
                           Arrays.sort((Double[])this.value, Comparator.nullsFirst(Comparator.naturalOrder()));
                        } else if (this.value instanceof Float[]) {
                           this.value = ((Float[])this.value).clone();
                           Arrays.sort((Float[])this.value, Comparator.nullsFirst(Comparator.naturalOrder()));
                        } else if (this.value instanceof BigDecimal[]) {
                           this.value = ((BigDecimal[])this.value).clone();
                           Arrays.sort((BigDecimal[])this.value, Comparator.nullsFirst(Comparator.naturalOrder()));
                        }

                        try {
                           if (this.column.getDataType() != null) {
                              MetaDataUtil.validateArray((Object[])this.value, this.column.getDataType());
                           } else {
                              MetaDataUtil.validateArray((Object[])this.value, this.column.getType());
                           }
                        } catch (MetaDataException var9) {
                           throw new IllegalArgumentException(var9.getMessage(), var9);
                        }
                     }

                     boolean criteriaValueIsAnArray = this.value != null && this.value.getClass().isArray();
                     boolean isMultiArgumentComparator = 8 == this.comparator || 9 == this.comparator || 14 == this.comparator || 15 == this.comparator;
                     boolean isMultiAndSingleArgComparator = 2 == this.comparator || 3 == this.comparator;
                     if (criteriaValueIsAnArray && !isMultiArgumentComparator && !isMultiAndSingleArgComparator) {
                        throw new IllegalArgumentException(
                           "Criteria "
                              + this
                              + ". Input array \" "
                              + this.value.toString()
                              + " \" received, which cannot be used with QueryConstants"
                              + this.getString(this.comparator)
                        );
                     } else if (this.value != null
                        && !Criteria.this.isCriteriaTemplate(String.valueOf(this.value))
                        && !criteriaValueIsAnArray
                        && isMultiArgumentComparator
                        && !isMultiAndSingleArgComparator) {
                        throw new IllegalArgumentException(
                           "Criteria "
                              + this
                              + ". Input \" "
                              + this.value.toString()
                              + " \" received, which cannot be used with QueryConstants"
                              + this.getString(this.comparator)
                        );
                     } else {
                        switch (columnType) {
                           case -6:
                           case -5:
                           case 3:
                           case 4:
                           case 6:
                           case 8:
                              if (this.value != null
                                 && !(this.value instanceof Number)
                                 && !(this.value instanceof Number[])
                                 && !(this.value instanceof String)
                                 && !(this.value instanceof int[])
                                 && !(this.value instanceof float[])
                                 && !(this.value instanceof long[])
                                 && !(this.value instanceof double[])
                                 && !(this.value instanceof String[])
                                 && !(this.value instanceof UniqueValueHolder)
                                 && !(this.value instanceof UniqueValueHolder[])
                                 && !(this.value instanceof Object[])) {
                                 throw new IllegalArgumentException(
                                    "Invalid input \""
                                       + this.value.getClass().getCanonicalName()
                                       + "\" received, which cannot be compared for NUMERIC(TINYINT/INTEGER/BIGINT/FLOAT/DOUBLE/DECIMAL) Column :: "
                                       + this.column
                                 );
                              }
                              break;
                           case 12:
                              if (this.value != null && !(this.value instanceof String) && !(this.value instanceof Object[])) {
                                 throw new IllegalArgumentException(
                                    "Invalid input \""
                                       + this.value.getClass().getCanonicalName()
                                       + "\" received, which cannot be compared for CHAR Column :: "
                                       + this.column
                                 );
                              }
                              break;
                           case 16:
                              if (this.comparator == 12
                                 || this.comparator == 13
                                 || this.comparator == 10
                                 || this.comparator == 11
                                 || this.comparator == 14
                                 || this.comparator == 15
                                 || this.comparator == 4
                                 || this.comparator == 6
                                 || this.comparator == 5
                                 || this.comparator == 7) {
                                 throw new IllegalArgumentException("Comparator :: " + this.comparator + " is not applicable for BOOLEAN columns");
                              }

                              if (this.value != null
                                 && !(this.value instanceof Boolean)
                                 && !(this.value instanceof Boolean[])
                                 && !(this.value instanceof boolean[])
                                 && !(this.value instanceof String)
                                 && !(this.value instanceof String[])) {
                                 throw new IllegalArgumentException(
                                    "Invalid input \""
                                       + this.value.getClass().getCanonicalName()
                                       + "\" received, which cannot be compared for BOOLEAN Column :: "
                                       + this.column
                                 );
                              }

                              if (8 != this.comparator && 9 != this.comparator && (this.value instanceof Boolean[] || this.value instanceof String[])) {
                                 throw new IllegalArgumentException(
                                    "Invalid input in the criterion :: "
                                       + this
                                       + " \" "
                                       + this.value.getClass().getCanonicalName()
                                       + " \" received, which cannot be used with QueryConstants "
                                       + this.comparator
                                 );
                              }
                              break;
                           case 91:
                           case 92:
                           case 93:
                              if (this.comparator == 12 || this.comparator == 13 || this.comparator == 10 || this.comparator == 11) {
                                 throw new IllegalArgumentException("Comparator :: " + this.comparator + " is not applicable for DATE/TIME/TIMESTAMP columns");
                              }

                              if (this.value != null
                                 && !(this.value instanceof Date)
                                 && !(this.value instanceof Date[])
                                 && !Criteria.this.isCriteriaTemplate(String.valueOf(this.value))) {
                                 throw new IllegalArgumentException(
                                    "Invalid input \""
                                       + this.value.getClass().getCanonicalName()
                                       + "\" received, which cannot be compared for DATE Column :: "
                                       + this.column
                                 );
                              }
                              break;
                           default:
                              if (!DataTypeUtil.isUDT(this.column.getDataType())) {
                                 throw new IllegalArgumentException("Unknown type " + this.column.getType() + " received for the column :: " + this.column);
                              }

                              if (Criteria.this.isCriteriaTemplate(String.valueOf(this.value))) {
                                 this.isInputValidated = true;
                              } else {
                                 DataTypeManager.getDataTypeDefinition(this.column.getDataType())
                                    .getMeta()
                                    .validateCriteriaInput(this.column, this.value, this.comparator, this.caseSensitive);
                              }
                        }

                        this.isInputValidated = true;
                     }
                  } else {
                     throw new IllegalArgumentException("Unknown value-type provided for a boolean column [" + this.column + "] ");
                  }
               }
            }
         }
      }

      private void transformValueForMatches() {
         if (DataTypeUtil.isUDT(this.column.getDataType())) {
            if (DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getMeta() != null) {
               this.value = DataTypeManager.getDataTypeDefinition(this.column.getDataType())
                  .getMeta()
                  .transformValueForCriteriaMatches(this.column, this.value, this.comparator, this.caseSensitive);
               this.isInputTransformedForMatches = true;
            } else {
               throw new IllegalArgumentException(
                  "DataTypeMetaInfo is not defined for type :: " + DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getDataType()
               );
            }
         } else {
            int columnType = this.column.getType();
            String datatype = this.column.getDataType();
            if (DataTypeUtil.isEDT(columnType)) {
               datatype = DataTypeManager.getDataTypeDefinition(columnType).getBaseType();
               columnType = DataTypeUtil.getJavaSQLType(datatype);
            }

            if (columnType == 16
               && !(this.value instanceof Column)
               && this.value != null
               && this.comparator != 8
               && this.comparator != 9
               && !(this.value instanceof Boolean)
               && (this.value instanceof Integer || this.value instanceof Long || this.value instanceof String)) {
               String strValue = String.valueOf(this.value);
               if (Criteria.this.isCriteriaTemplate(strValue)) {
                  return;
               }

               this.value = this.getBooleanValue(strValue);
            }

            if ((columnType == 91 || columnType == 92) && Configuration.getString("criteria.validate.datetime.values", "false").equalsIgnoreCase("true")) {
               this.transformValueAsTypeSpecific();
            }

            if (this.value != null && !(this.value instanceof Column)) {
               if (this.comparator != 8 && this.comparator != 9 && this.comparator != 14 && this.comparator != 15) {
                  if (this.value instanceof UniqueValueHolder || this.value instanceof UniqueValueHolder[]) {
                     return;
                  }

                  try {
                     if (this.value instanceof Object[]) {
                        if (this.comparator != 2 && this.comparator != 3) {
                           throw new IllegalArgumentException("Array value is not valid for " + this.comparator + " comparator");
                        }

                        for (int i = 0; i < ((Object[])((Object[])this.value)).length; i++) {
                           ((Object[])this.value)[i] = this.convertValue(((Object[])this.value)[i], datatype, columnType);
                        }
                     } else {
                        this.value = this.convertValue(this.value, datatype, columnType);
                     }
                  } catch (MetaDataException var9) {
                     throw new IllegalArgumentException(var9.getMessage(), var9);
                  }
               } else if (this.value instanceof String) {
                  String str = (String)this.value;
                  if (Criteria.this.isCriteriaTemplate(str)) {
                     return;
                  }

                  if (str.startsWith("(") && str.endsWith(")")) {
                     str = str.substring(1, str.length() - 1);
                     StringTokenizer tok = new StringTokenizer(str, ",");
                     switch (columnType) {
                        case -6:
                        case 4:
                           int[] vals = new int[tok.countTokens()];
                           int i = 0;

                           while (tok.hasMoreTokens()) {
                              vals[i++] = Integer.parseInt(tok.nextToken().trim());
                           }

                           this.value = vals;
                           break;
                        case -5:
                           long[] vals = new long[tok.countTokens()];
                           int i = 0;

                           while (tok.hasMoreTokens()) {
                              vals[i++] = Long.parseLong(tok.nextToken().trim());
                           }

                           this.value = vals;
                           break;
                        case 1:
                        case 12:
                           String[] vals = new String[tok.countTokens()];
                           int i = 0;

                           while (tok.hasMoreTokens()) {
                              vals[i++] = tok.nextToken();
                           }

                           this.value = vals;
                           break;
                        case 16:
                           boolean[] vals = new boolean[tok.countTokens()];
                           int i = 0;

                           while (tok.hasMoreTokens()) {
                              vals[i++] = this.getBooleanValue(tok.nextToken().trim());
                           }

                           this.value = vals;
                           break;
                        default:
                           Criteria.OUT.log(Level.WARNING, "Unknown type received for tranforming");
                     }
                  }
               } else {
                  try {
                     Array.getLength(this.value);
                  } catch (Exception var8) {
                     throw new IllegalArgumentException("Value for IN/NOT_IN comparator is not an array", var8);
                  }

                  if (this.value instanceof UniqueValueHolder[]) {
                     return;
                  }

                  try {
                     if (this.column.getDataType() != null) {
                        this.value = MetaDataUtil.convertArray(this.value, this.column.getDataType());
                     } else {
                        this.value = MetaDataUtil.convertArray(this.value, MetaDataUtil.getSQLTypeAsString(this.column.getType()));
                     }
                  } catch (MetaDataException var7) {
                     throw new IllegalArgumentException(var7.getMessage(), var7);
                  }
               }
            }

            if ((columnType == 1 || columnType == 12)
               && Configuration.getString("transform.value.for.caseinsensitivity", "false").equalsIgnoreCase("true")
               && !this.caseSensitive
               && this.comparator != 2
               && this.comparator != 3) {
               if (this.value instanceof Object[]) {
                  Object[] values = (Object[])this.value;
                  String[] rhsValue = new String[values.length];

                  for (int i = 0; i < values.length; i++) {
                     if (values[i] != null) {
                        rhsValue[i] = values[i].toString().toUpperCase(Locale.ENGLISH);
                     }
                  }

                  this.value = rhsValue;
               } else if (this.value instanceof String) {
                  this.value = this.value.toString().toUpperCase(Locale.ENGLISH);
               }
            }

            this.isInputTransformedForMatches = true;
         }
      }

      private void transformValue() {
         if (DataTypeUtil.isUDT(this.column.getType())) {
            if (DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getMeta() == null) {
               throw new IllegalArgumentException(
                  "DataTypeMetaInfo is not defined for type :: " + DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getDataType()
               );
            }

            this.value = DataTypeManager.getDataTypeDefinition(this.column.getDataType())
               .getMeta()
               .transformValueForCriteriaQuery(this.column, this.value, this.comparator, this.caseSensitive);
         }

         if (this.value != QueryConstants.PREPARED_STMT_CONST) {
            if (!(this.value instanceof UniqueValueHolder) && !(this.value instanceof UniqueValueHolder[])) {
               int columnType = this.column.getType();
               String datatype = this.column.getDataType();
               if (DataTypeUtil.isEDT(columnType)) {
                  datatype = DataTypeManager.getDataTypeDefinition(columnType).getBaseType();
                  columnType = DataTypeUtil.getJavaSQLType(datatype);
               }

               if (this.value != null && !(this.value instanceof Column) && (this.comparator == 8 || this.comparator == 9)) {
                  if (this.value instanceof String) {
                     String str = (String)this.value;
                     if (str.startsWith("${") && str.endsWith("}")) {
                        return;
                     }

                     if (str.startsWith("(") && str.endsWith(")")) {
                        str = str.substring(1, str.length() - 1);
                        StringTokenizer tok = new StringTokenizer(str, ",");
                        switch (columnType) {
                           case -6:
                           case 4:
                              int[] vals = new int[tok.countTokens()];
                              int i = 0;

                              while (tok.hasMoreTokens()) {
                                 vals[i++] = Integer.parseInt(tok.nextToken().trim());
                              }

                              this.value = vals;
                              break;
                           case -5:
                              long[] vals = new long[tok.countTokens()];
                              int i = 0;

                              while (tok.hasMoreTokens()) {
                                 vals[i++] = Long.parseLong(tok.nextToken().trim());
                              }

                              this.value = vals;
                              break;
                           case 1:
                           case 12:
                              String[] vals = new String[tok.countTokens()];
                              int i = 0;

                              while (tok.hasMoreTokens()) {
                                 vals[i++] = tok.nextToken();
                              }

                              this.value = vals;
                              break;
                           case 16:
                              boolean[] vals = new boolean[tok.countTokens()];
                              int i = 0;

                              while (tok.hasMoreTokens()) {
                                 vals[i++] = this.getBooleanValue(tok.nextToken().trim());
                              }

                              this.value = vals;
                              break;
                           default:
                              Criteria.OUT.log(Level.WARNING, "Unknown type received for tranforming");
                        }
                     }
                  }

                  try {
                     Array.getLength(this.value);
                  } catch (Exception var7) {
                     throw new IllegalArgumentException("Value for IN/NOT_IN comparator is not an array", var7);
                  }
               }
            }
         }
      }

      private Object convertValue(Object value, String dataType, int type) throws MetaDataException {
         Object retVal = value;
         if (!(value instanceof String)) {
            if (dataType != null) {
               if (dataType.equalsIgnoreCase("CHAR") || dataType.equalsIgnoreCase("NCHAR") || dataType.equalsIgnoreCase("SCHAR")) {
                  retVal = MetaDataUtil.convert(value, this.column.getDataType());
               } else if (dataType.equalsIgnoreCase("INTEGER") && value instanceof Long) {
                  retVal = MetaDataUtil.convert(value, this.column.getDataType());
               }
            } else if (type == 1 || type == -15 || type == -9 || type == 12 || type == -1 || type == -16) {
               retVal = MetaDataUtil.convert(value, this.column.getType());
            }
         } else if (this.comparator != 2 && this.comparator != 3 || !((String)value).contains("*") && !((String)value).contains("?")) {
            String str = (String)value;
            if (Criteria.this.isCriteriaTemplate(str)) {
               return value;
            }

            if (this.checkPatternInNumericalString(str)
               && (
                  null != dataType
                     ? !dataType.equals("CHAR")
                        && !dataType.equals("SCHAR")
                        && !dataType.equals("NCHAR")
                        && !dataType.equals("TIME")
                        && !dataType.equals("DATE")
                        && !dataType.equals("TIMESTAMP")
                        && !dataType.equals("DATETIME")
                     : !MetaDataUtil.getSQLTypeAsString(type).equals("CHAR")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("SCHAR")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("NCHAR")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("TIME")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("DATE")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("TIMESTAMP")
                        && !MetaDataUtil.getSQLTypeAsString(type).equals("DATETIME")
               )) {
               return value;
            }

            if (dataType != null) {
               retVal = MetaDataUtil.convert(value, this.column.getDataType());
            } else {
               retVal = MetaDataUtil.convert(value, this.column.getType());
            }
         }

         return retVal;
      }

      boolean checkPatternInNumericalString(String str) {
         return str.endsWith("*") && str.matches(".*\\d+?\\*+?") || str.matches("\\**?\\d+?");
      }

      private boolean getBooleanValue(String s) {
         String strValue = s.trim();
         if (strValue.equalsIgnoreCase("true") || strValue.equals("1") || strValue.equalsIgnoreCase("t")) {
            return Boolean.TRUE;
         } else if (!strValue.equalsIgnoreCase("false") && !strValue.equals("0") && !strValue.equalsIgnoreCase("f")) {
            throw new IllegalArgumentException("Unknown value [" + s + "] set for BOOLEAN column [" + this.column + "]");
         } else {
            return Boolean.FALSE;
         }
      }

      @Override
      public int hashCode() {
         if (this.hashCode == -1) {
            this.hashCode = QueryUtil.hashCode(this.column) + QueryUtil.hashCode(this.value) + this.comparator;
         }

         return this.hashCode;
      }

      @Override
      public boolean equals(Object obj) {
         if (this == obj) {
            return true;
         } else if (!(obj instanceof Criteria.Criterion)) {
            return false;
         } else {
            Criteria.Criterion ctr = (Criteria.Criterion)obj;
            boolean equals = false;
            equals = this.comparator == ctr.comparator;
            if (!equals) {
               return false;
            } else {
               equals = this.column.equals(ctr.column);
               if (!equals) {
                  return false;
               } else {
                  equals = this.value == null && ctr.value == null || this.equalValue(ctr.value);
                  return !equals ? false : this.caseSensitive == ctr.caseSensitive;
               }
            }
         }
      }

      private boolean equalValue(Object value) {
         if (this.value == null) {
            return false;
         } else {
            if (this.comparator == 8 || this.comparator == 9 || this.comparator == 14 || this.comparator == 15) {
               if (this.value instanceof int[]) {
                  if (value instanceof int[]) {
                     return Arrays.equals((int[])this.value, (int[])value);
                  }

                  return false;
               }

               if (this.value instanceof long[]) {
                  if (value instanceof long[]) {
                     return Arrays.equals((long[])this.value, (long[])value);
                  }

                  return false;
               }

               if (this.value instanceof String[]) {
                  if (value instanceof String[]) {
                     return Arrays.equals((Object[])((String[])this.value), (Object[])((String[])value));
                  }

                  return false;
               }

               if (this.value instanceof Object[]) {
                  if (value instanceof Object[]) {
                     return Arrays.equals((Object[])this.value, (Object[])value);
                  }

                  if (value.getClass().isArray()) {
                     return Arrays.equals((Object[])this.value, this.getAsObjectArray(value));
                  }

                  return false;
               }
            }

            return this.value.equals(value);
         }
      }

      private Object[] getAsObjectArray(Object value) {
         int length = Array.getLength(value);
         Object[] obj = new Object[length];

         for (int i = 0; i < length; i++) {
            obj[i] = Array.get(value, i);
         }

         return obj;
      }

      public boolean matches(Properties props) {
         String propVal = props.getProperty(this.column.getColumnName());
         return propVal == null ? false : this.matches(propVal, this.value);
      }

      private Object getValue(Row row, Column c) {
         if (c.getColumnIndex() == -1) {
            c.setType(row.getSQLType(row.findColumn(c.getColumnName())));
            return row.get(c.getColumnName());
         } else {
            row.getColumns();
            c.setType(row.getSQLType(c.getColumnIndex()));
            return row.get(c.getColumnIndex());
         }
      }

      private boolean matches(Object lhsColumn, Object rhsColumn, Map map) {
         if (map.containsKey(rhsColumn) && map.containsKey(lhsColumn)) {
            Object lhsData = map.get(lhsColumn);
            Object rhsData = map.get(rhsColumn);
            return this.matches(lhsData, rhsData);
         } else {
            return false;
         }
      }

      private boolean matches(Object lhsData, Object rhsData) {
         if (lhsData == null || rhsData == null) {
            return false;
         } else if (!(lhsData instanceof UniqueValueHolder) && !(rhsData instanceof UniqueValueHolder)) {
            if (!lhsData.getClass().equals(rhsData.getClass())) {
               throw new IllegalArgumentException("LHS Column and the RHS Column differ in DataTypes.");
            } else {
               Comparable comparableLHSData = null;
               Comparable comparableRHSData = null;
               if (this.caseSensitive) {
                  comparableLHSData = (Comparable)(lhsData instanceof Boolean ? lhsData.toString() : (Comparable)lhsData);
                  comparableRHSData = (Comparable)(rhsData instanceof Boolean ? rhsData.toString() : (Comparable)rhsData);
               } else {
                  comparableLHSData = (Comparable)(lhsData instanceof Boolean
                     ? lhsData.toString()
                     : (lhsData instanceof String ? ((String)lhsData).toUpperCase(Locale.ENGLISH) : (Comparable)lhsData));
                  comparableRHSData = (Comparable)(rhsData instanceof Boolean
                     ? rhsData.toString()
                     : (rhsData instanceof String ? ((String)rhsData).toUpperCase(Locale.ENGLISH) : (Comparable)rhsData));
               }

               int comparedValue = comparableLHSData.compareTo(comparableRHSData);
               switch (this.comparator) {
                  case 0:
                  case 2:
                  case 8:
                  case 10:
                  case 11:
                  case 12:
                  case 20:
                  case 21:
                  case 22:
                     return comparedValue == 0;
                  case 1:
                  case 3:
                  case 9:
                  case 13:
                  case 23:
                     return comparedValue != 0;
                  case 4:
                     return comparedValue >= 0;
                  case 5:
                     return comparedValue > 0;
                  case 6:
                     return comparedValue <= 0;
                  case 7:
                     return comparedValue < 0;
                  case 14:
                  case 15:
                  case 16:
                  case 17:
                  case 18:
                  case 19:
                  default:
                     return false;
               }
            }
         } else {
            return this.matchesForUVH(lhsData, rhsData);
         }
      }

      public boolean matches(Row row) {
         return this.matches(row, Criteria.this.treatNullAsValue);
      }

      public boolean matches(Row row, boolean treatNullAsValue) {
         Object lhsValue = this.getValue(row, this.column);
         return this.value instanceof Column
            ? this.matches(lhsValue, this.getValue(row, (Column)this.value))
            : this.matches(lhsValue, this.value, treatNullAsValue);
      }

      public boolean matches(Map map, boolean treatNullAsValue) {
         Object val = map.get(this.column);
         if (this.value instanceof Column) {
            return this.matches(this.column, this.value, map);
         } else {
            boolean keyExist = map.containsKey(this.column);
            return !keyExist ? false : this.matches(val, this.value, treatNullAsValue);
         }
      }

      private boolean matches(Object lhsValue, Object rhsValue, boolean treatNullAsValue) {
         if (!treatNullAsValue
            || this.comparator != 3 && this.comparator != 1
            || (lhsValue != null || rhsValue == null) && (rhsValue != null || lhsValue == null)) {
            if (lhsValue == null && rhsValue != null) {
               return rhsValue instanceof Object[] && this.comparator == 8 ? Arrays.asList((Object[])rhsValue).contains(null) : false;
            } else {
               if (rhsValue == null) {
                  switch (this.comparator) {
                     case 0:
                     case 2:
                        return lhsValue == rhsValue;
                     case 1:
                     case 3:
                        return lhsValue != rhsValue;
                     case 4:
                     case 5:
                     case 6:
                     case 7:
                     case 8:
                     case 9:
                     case 10:
                     case 11:
                     case 12:
                     case 13:
                     case 14:
                     case 15:
                     case 20:
                     case 21:
                     case 22:
                     case 23:
                        return false;
                     case 16:
                     case 17:
                     case 18:
                     case 19:
                  }
               }

               int type = this.column.getType();
               if ((lhsValue instanceof UniqueValueHolder || rhsValue instanceof UniqueValueHolder || rhsValue instanceof UniqueValueHolder[])
                  && !Object[].class.equals(rhsValue.getClass())) {
                  return this.matchesForUVH(lhsValue, rhsValue);
               } else if ((type == 4 || type == -5) && Object[].class.equals(rhsValue.getClass())) {
                  return this.checkInHybridArray(lhsValue);
               } else {
                  switch (type) {
                     case -6:
                     case -5:
                     case 3:
                     case 4:
                     case 6:
                     case 8:
                        if (!(rhsValue instanceof Number)
                           && !(rhsValue instanceof Number[])
                           && !(rhsValue instanceof String)
                           && !(rhsValue instanceof String[])
                           && !(rhsValue instanceof int[])
                           && !(rhsValue instanceof float[])
                           && !(rhsValue instanceof long[])
                           && (!(rhsValue instanceof double[]) || !(lhsValue instanceof Number))) {
                           throw new IllegalArgumentException(
                              "Invalid input \" "
                                 + rhsValue.getClass().getCanonicalName()
                                 + " \" received for numeric column "
                                 + this.column
                                 + " which cannot be compared with : "
                                 + lhsValue.getClass().getName()
                           );
                        } else {
                           return this.matches(type, (Number)lhsValue, rhsValue);
                        }
                     case 12:
                        if (!(rhsValue instanceof String) && (!(rhsValue instanceof Object[]) || !(lhsValue instanceof String))) {
                           throw new IllegalArgumentException(
                              "Criteria "
                                 + this
                                 + ". Unknown type "
                                 + rhsValue.getClass().getCanonicalName()
                                 + " received for String column "
                                 + this.column
                                 + " which cannot be compared : "
                                 + lhsValue.getClass().getName()
                           );
                        }

                        return this.matches((String)lhsValue, rhsValue);
                     case 16:
                        if (!(rhsValue instanceof Boolean)
                              && !(rhsValue instanceof Boolean[])
                              && !(rhsValue instanceof boolean[])
                              && !(rhsValue instanceof String)
                              && !(rhsValue instanceof String[])
                           || !(lhsValue instanceof Boolean) && !(lhsValue instanceof String)) {
                           throw new IllegalArgumentException(
                              "Criteria "
                                 + this
                                 + ". The value is an instance of, "
                                 + rhsValue.getClass().getCanonicalName()
                                 + " for Boolean column "
                                 + this.column
                                 + " instead of Boolean as required "
                           );
                        }

                        return this.matchesForBoolean(lhsValue, rhsValue);
                     case 91:
                     case 92:
                     case 93:
                        if (!(rhsValue instanceof Date) && !(rhsValue instanceof Date[]) && !(lhsValue instanceof String) && !(lhsValue instanceof Date)) {
                           throw new IllegalArgumentException(
                              "Criteria "
                                 + this
                                 + ". The value is an instance of, "
                                 + rhsValue.getClass().getCanonicalName()
                                 + " for Date/Time/Timestamp column "
                                 + this.column
                                 + " instead of Date/Timestamp/Time as required "
                           );
                        }

                        return this.matches((Date)lhsValue, rhsValue);
                     default:
                        if (this.comparator == 2) {
                           return this.checkForLike(lhsValue.toString(), rhsValue);
                        } else if (this.comparator == 3) {
                           return !this.checkForLike(lhsValue.toString(), rhsValue);
                        } else if (!DataTypeUtil.isUDT(this.column.getDataType())) {
                           throw new IllegalArgumentException(
                              "Unknown type " + type + " received for column " + this.column + " which cannot be compared : " + lhsValue.getClass().getName()
                           );
                        } else if (DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getMeta() != null) {
                           return DataTypeManager.getDataTypeDefinition(this.column.getDataType())
                              .getMeta()
                              .matches(this.comparator, lhsValue, rhsValue, this.caseSensitive);
                        } else {
                           throw new IllegalArgumentException(
                              "DataTypeMetaInfo is not defined for type :: " + DataTypeManager.getDataTypeDefinition(this.column.getDataType()).getDataType()
                           );
                        }
                  }
               }
            }
         } else {
            return true;
         }
      }

      private boolean matches(int type, Number mapValue, Object rhsValue) {
         Number valueInCriteria = null;
         if (rhsValue instanceof String) {
            try {
               String criValue = rhsValue.toString();
               if (this.comparator == 2 || this.comparator == 3) {
                  criValue = criValue.replace("?", "");
                  criValue = criValue.replace("*", "");
               }

               valueInCriteria = new BigDecimal(criValue);
            } catch (NumberFormatException var8) {
               throw new IllegalArgumentException(
                  var8.getClass()
                     + " Invalid input for Criteria Object value ["
                     + rhsValue.toString()
                     + "], which cannot be compared with "
                     + mapValue.getClass().getName()
               );
            }
         } else {
            if (!(rhsValue instanceof Number)) {
               if (8 == this.comparator
                  || 9 == this.comparator
                  || 14 == this.comparator
                  || 15 == this.comparator
                  || this.comparator == 2 && rhsValue instanceof String[]
                  || this.comparator == 3 && rhsValue instanceof String[]) {
                  return this.matchesForMultiValues(type, mapValue, rhsValue);
               }

               throw new IllegalArgumentException(
                  "Criteria "
                     + this
                     + ". Input array \" "
                     + rhsValue.toString()
                     + " \" received, which cannot be used with QueryConstants"
                     + this.getString(this.comparator)
               );
            }

            valueInCriteria = (Number)rhsValue;
         }

         Comparable cValue;
         Comparable mValue;
         switch (type) {
            case -6:
            case 4:
               mValue = mapValue.intValue();
               cValue = valueInCriteria.intValue();
               break;
            case -5:
               mValue = mapValue.longValue();
               cValue = valueInCriteria.longValue();
               break;
            case -4:
            case -3:
            case -2:
            case -1:
            case 0:
            case 1:
            case 2:
            case 5:
            case 7:
            case 8:
            default:
               mValue = mapValue.doubleValue();
               cValue = valueInCriteria.doubleValue();
               break;
            case 3:
               mValue = new BigDecimal(mapValue.toString());
               cValue = new BigDecimal(valueInCriteria.toString());
               break;
            case 6:
               mValue = mapValue.floatValue();
               cValue = valueInCriteria.floatValue();
         }

         int compareTo = mValue.compareTo(cValue);
         switch (this.comparator) {
            case 0:
               return compareTo == 0;
            case 1:
               return compareTo != 0;
            case 2:
               if (type == 3) {
                  return compareTo == 0;
               }
            case 3:
               if (type == 3) {
                  return compareTo != 0;
               }
            case 8:
            case 9:
            case 14:
            case 15:
               return this.matchesForMultiValues(type, mapValue, rhsValue);
            case 4:
               return compareTo >= 0;
            case 5:
               return compareTo > 0;
            case 6:
               return compareTo <= 0;
            case 7:
               return compareTo < 0;
            case 10:
            case 20:
               return mapValue.toString().startsWith(rhsValue.toString());
            case 11:
            case 21:
               return mapValue.toString().endsWith(rhsValue.toString());
            case 12:
            case 22:
               return mapValue.toString().contains(rhsValue.toString());
            case 13:
            case 23:
               return !mapValue.toString().contains(rhsValue.toString());
            case 16:
            case 17:
            case 18:
            case 19:
            default:
               Criteria.OUT.log(Level.WARNING, "Unknown comparator recieved {0}", this.comparator);
               return false;
         }
      }

      private boolean matchesForMultiValues(int type, Object mapValue, Object rhsValue) {
         switch (this.comparator) {
            case 2:
               return this.checkForLike(mapValue.toString(), rhsValue);
            case 3:
               return !this.checkForLike(mapValue.toString(), rhsValue);
            case 4:
            case 5:
            case 6:
            case 7:
            case 10:
            case 11:
            case 12:
            case 13:
            default:
               return false;
            case 8:
               return this.checkInArray(type, (Number)mapValue, rhsValue);
            case 9:
               return !this.checkInArray(type, (Number)mapValue, rhsValue);
            case 14:
               return this.checkForBetween(type, (Number)mapValue, rhsValue);
            case 15:
               return !this.checkForBetween(type, (Number)mapValue, rhsValue);
         }
      }

      private boolean checkForBetween(int type, Number mapValue, Object rhsValue) {
         if (rhsValue instanceof Object[]) {
            Object[] between = (Object[])rhsValue;
            if (between.length != 2) {
               throw new IllegalArgumentException("QueryConstants BETWEEN/NOTBETWEEN received, Object Value Array should have two values");
            } else {
               Arrays.sort(between);
               switch (type) {
                  case -6:
                  case 4:
                     return (Integer)between[0] <= mapValue.intValue() && (Integer)between[1] >= mapValue.intValue();
                  case -5:
                     return (Long)between[0] <= mapValue.longValue() && (Long)between[1] >= mapValue.longValue();
                  case -4:
                  case -3:
                  case -2:
                  case -1:
                  case 0:
                  case 1:
                  case 2:
                  case 5:
                  case 7:
                  default:
                     return false;
                  case 3:
                     Comparable from = (BigDecimal)between[0];
                     Comparable to = (BigDecimal)between[1];
                     return (from.compareTo((BigDecimal)mapValue) == -1 || from.compareTo((BigDecimal)mapValue) == 0)
                        && (to.compareTo((BigDecimal)mapValue) == 1 || to.compareTo((BigDecimal)mapValue) == 0);
                  case 6:
                     return (Float)between[0] <= mapValue.floatValue() && (Float)between[1] >= mapValue.floatValue();
                  case 8:
                     return (Double)between[0] <= mapValue.doubleValue() && (Double)between[1] >= mapValue.doubleValue();
               }
            }
         } else {
            throw new IllegalArgumentException("QueryConstants BETWEEN/NOTBETWEEN received, Object Value should be an Array ");
         }
      }

      private boolean checkInHybridArray(Object mapValue) {
         Object[] criteriaValue = (Object[])this.value;
         int length = criteriaValue.length;

         for (int i = 0; i < length; i++) {
            if (criteriaValue[i] instanceof String) {
               try {
                  switch (this.column.getType()) {
                     case -5:
                        criteriaValue[i] = new Long(criteriaValue[i].toString());
                        break;
                     case 4:
                        criteriaValue[i] = new Integer(criteriaValue[i].toString());
                        break;
                     case 16:
                        String s = criteriaValue[i].toString();
                        criteriaValue[i] = !s.equalsIgnoreCase("true") && !s.equalsIgnoreCase("1") ? Boolean.FALSE : Boolean.TRUE;
                        break;
                     default:
                        Criteria.OUT.log(Level.WARNING, " Hybrid array given for unknown datatype");
                  }
               } catch (NumberFormatException var6) {
                  throw new IllegalArgumentException(
                     "Invalid input for Criteria value [" + criteriaValue[i].toString() + "], which cannot be compared with " + mapValue.getClass().getName()
                  );
               }
            } else if (!(criteriaValue[i] instanceof UniqueValueHolder) && !(criteriaValue[i] instanceof Number)) {
               throw new IllegalArgumentException(
                  "Invalid input in the criterion :: "
                     + this
                     + " \" "
                     + this.value.getClass().getCanonicalName()
                     + " \" received, which cannot be compared with : "
                     + criteriaValue.getClass().getName()
               );
            }
         }

         boolean isContain = Arrays.asList(criteriaValue).contains(mapValue);
         return this.comparator == 8 ? isContain : !isContain;
      }

      private boolean checkInArray(int type, Number mapValue, Object rhsValue) {
         if (rhsValue instanceof Object[] && type != 3) {
            Arrays.sort((Object[])rhsValue);
            return Arrays.binarySearch((Object[])rhsValue, mapValue) > -1;
         } else {
            switch (type) {
               case -6:
               case 4:
                  Arrays.sort((int[])rhsValue);
                  return Arrays.binarySearch((int[])rhsValue, mapValue.intValue()) > -1;
               case -5:
                  Arrays.sort((long[])rhsValue);
                  return Arrays.binarySearch((long[])rhsValue, mapValue.longValue()) > -1;
               case -4:
               case -3:
               case -2:
               case -1:
               case 0:
               case 1:
               case 2:
               case 5:
               case 7:
               default:
                  return false;
               case 3:
                  for (int i = 0; i < ((Object[])((Object[])rhsValue)).length; i++) {
                     if (((BigDecimal)mapValue).compareTo(((BigDecimal[])rhsValue)[i]) == 0) {
                        return true;
                     }
                  }

                  return false;
               case 6:
                  Arrays.sort((float[])rhsValue);
                  return Arrays.binarySearch((float[])rhsValue, mapValue.floatValue()) > -1;
               case 8:
                  Arrays.sort((double[])rhsValue);
                  return Arrays.binarySearch((double[])rhsValue, mapValue.doubleValue()) > -1;
            }
         }
      }

      private boolean matches(String mapValue, Object rhsValue) {
         boolean result = false;
         if (14 != this.comparator
            && 15 != this.comparator
            && 8 != this.comparator
            && 9 != this.comparator
            && 2 != this.comparator
            && 3 != this.comparator
            && rhsValue instanceof Object[]) {
            throw new IllegalArgumentException("Criteria ObjectValue Object[] received, cannot use with QueryConstants " + this.getString(this.comparator));
         } else {
            switch (this.comparator) {
               case 0:
                  if (this.caseSensitive) {
                     result = mapValue.equals(rhsValue.toString());
                  } else {
                     result = mapValue.equalsIgnoreCase(rhsValue.toString());
                  }
                  break;
               case 1:
                  if (this.caseSensitive) {
                     result = !mapValue.equals(rhsValue.toString());
                  } else {
                     result = !mapValue.equalsIgnoreCase(rhsValue.toString());
                  }
                  break;
               case 2:
                  result = this.checkForLike(mapValue, rhsValue);
                  break;
               case 3:
                  result = !this.checkForLike(mapValue, rhsValue);
                  break;
               case 4:
                  if (this.caseSensitive) {
                     result = mapValue.compareTo(String.valueOf(rhsValue)) >= 0;
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) >= 0;
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) >= 0;
                  }
                  break;
               case 5:
                  if (this.caseSensitive) {
                     result = mapValue.compareTo(String.valueOf(rhsValue)) > 0;
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) > 0;
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) > 0;
                  }
                  break;
               case 6:
                  if (this.caseSensitive) {
                     result = mapValue.compareTo(String.valueOf(rhsValue)) <= 0;
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) <= 0;
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) <= 0;
                  }
                  break;
               case 7:
                  if (this.caseSensitive) {
                     result = mapValue.compareTo(String.valueOf(rhsValue)) < 0;
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) < 0;
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) < 0;
                  }
                  break;
               case 8:
                  if (this.caseSensitive) {
                     result = Arrays.asList((Object[])rhsValue).contains(mapValue);
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = this.checkForCaseInsensitiveIn((Object[])rhsValue, mapValue);
                  } else {
                     result = Arrays.asList((Object[])rhsValue).contains(mapValue.toUpperCase(Locale.ENGLISH));
                  }
                  break;
               case 9:
                  if (this.caseSensitive) {
                     result = !Arrays.asList((Object[])rhsValue).contains(mapValue);
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = !this.checkForCaseInsensitiveIn((Object[])rhsValue, mapValue);
                  } else {
                     result = !Arrays.asList((Object[])rhsValue).contains(mapValue.toUpperCase(Locale.ENGLISH));
                  }
                  break;
               case 10:
               case 20:
                  if (this.caseSensitive) {
                     result = mapValue.startsWith(rhsValue.toString());
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).startsWith(rhsValue.toString().toUpperCase(Locale.ENGLISH));
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).startsWith(rhsValue.toString());
                  }
                  break;
               case 11:
               case 21:
                  if (this.caseSensitive) {
                     result = mapValue.endsWith(rhsValue.toString());
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).endsWith(rhsValue.toString().toUpperCase(Locale.ENGLISH));
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).endsWith(rhsValue.toString());
                  }
                  break;
               case 12:
               case 22:
                  if (this.caseSensitive) {
                     result = mapValue.toString().contains(rhsValue.toString());
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString().toUpperCase(Locale.ENGLISH));
                  } else {
                     result = mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString());
                  }
                  break;
               case 13:
               case 23:
                  if (this.caseSensitive) {
                     result = !mapValue.contains(rhsValue.toString());
                  } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                     result = !mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString().toUpperCase(Locale.ENGLISH));
                  } else {
                     result = !mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString());
                  }
                  break;
               case 14:
                  if (this.caseSensitive) {
                     result = this.checkForBetween(mapValue, rhsValue, true);
                  } else {
                     result = this.checkForBetween(mapValue, rhsValue, false);
                  }
                  break;
               case 15:
                  if (this.caseSensitive) {
                     result = !this.checkForBetween(mapValue, rhsValue, true);
                  } else {
                     result = !this.checkForBetween(mapValue, rhsValue, false);
                  }
               case 16:
               case 17:
               case 18:
               case 19:
            }

            return result;
         }
      }

      private boolean checkForBetween(String mapValue, Object value, boolean isCaseSensitive) {
         String[] criValue = (String[])value;
         if (criValue.length != 2) {
            throw new IllegalArgumentException(
               "QueryConstants " + this.getString(this.comparator) + " received, Criteria ObjectValue Array should have only two values"
            );
         } else {
            Arrays.sort((Object[])criValue);
            if (isCaseSensitive) {
               if (criValue[0].compareTo(mapValue) <= 0 && criValue[1].compareTo(mapValue) >= 0) {
                  return true;
               }
            } else if (criValue[0].compareToIgnoreCase(mapValue) <= 0 && criValue[1].compareToIgnoreCase(mapValue) >= 0) {
               return true;
            }

            return false;
         }
      }

      private boolean checkForCaseInsensitiveIn(Object[] value, String mapValue) {
         for (int i = 0; i < value.length; i++) {
            if (value[i] == null) {
               if (mapValue == null) {
                  return true;
               }
            } else if (value[i].toString().equalsIgnoreCase(mapValue)) {
               return true;
            }
         }

         return false;
      }

      private boolean checkForLike(String mapValue, Object value) {
         if (!this.isPatternValidated) {
            this.validatePattern(value);
         }

         if (null != this.convertedGlobToRegExList) {
            for (Pattern patternObj : this.convertedGlobToRegExList) {
               if (this.patternMatcher(mapValue, patternObj)) {
                  return true;
               }
            }

            return false;
         } else {
            return this.patternMatcher(mapValue, this.pattern);
         }
      }

      private void validatePattern(Object patternString) {
         Pattern patterns = null;
         if (patternString instanceof String[]) {
            this.convertedGlobToRegExList = new ArrayList<>();

            for (String tempStr : (String[])patternString) {
               tempStr = this.convertGlobToRegEx(tempStr);
               if (!Criteria.this.isCaseSensitive()) {
                  patterns = Pattern.compile(tempStr, 42);
               } else {
                  patterns = Pattern.compile(tempStr, 40);
               }

               this.convertedGlobToRegExList.add(patterns);
            }
         } else {
            this.convertedGlobToRegEx = this.convertGlobToRegEx(patternString.toString());
            if (!Criteria.this.isCaseSensitive()) {
               this.pattern = Pattern.compile(this.convertedGlobToRegEx, 42);
            } else {
               this.pattern = Pattern.compile(this.convertedGlobToRegEx, 40);
            }
         }

         this.isPatternValidated = true;
      }

      private boolean patternMatcher(String mapValue, Pattern patternObj) {
         this.matcher = patternObj.matcher(mapValue);
         return this.matcher.matches();
      }

      private String convertGlobToRegEx(String criValue) {
         Criteria.OUT.log(Level.FINE, "Value [{0}]", criValue);
         criValue = criValue.trim();
         int strLen = criValue.length();
         StringBuilder sb = new StringBuilder(strLen);
         boolean escaping = false;

         for (char currentChar : criValue.toCharArray()) {
            switch (currentChar) {
               case '$':
               case '%':
               case '(':
               case ')':
               case '+':
               case '.':
               case '@':
               case '[':
               case ']':
               case '^':
               case '{':
               case '|':
               case '}':
                  sb.append('\\');
                  sb.append(currentChar);
                  escaping = false;
                  break;
               case '*':
                  if (escaping) {
                     sb.append("\\*");
                  } else {
                     sb.append(".*");
                  }

                  escaping = false;
                  break;
               case '?':
                  if (escaping) {
                     sb.append("\\?");
                  } else {
                     sb.append('.');
                  }

                  escaping = false;
                  break;
               case '\\':
                  if (escaping) {
                     sb.append("\\\\");
                  }

                  escaping = !escaping;
                  break;
               default:
                  if (escaping) {
                     sb.append("\\\\");
                  }

                  sb.append(currentChar);
                  escaping = false;
            }
         }

         if (escaping) {
            sb.append("\\\\");
         }

         Criteria.OUT.log(Level.FINE, "Converted Criteria value [{0}]", sb.toString());
         return sb.toString();
      }

      private String[] toUpperCase(String[] value) {
         String[] newValue = value;

         for (int i = 0; i < newValue.length; i++) {
            newValue[i] = newValue[i].toUpperCase();
         }

         return newValue;
      }

      private boolean matches(Date mapValue, Object rhsValue) {
         switch (this.comparator) {
            case 0:
            case 2:
               return mapValue.equals((Date)rhsValue);
            case 1:
            case 3:
               return !mapValue.equals((Date)rhsValue);
            case 4:
               return mapValue.compareTo((Date)rhsValue) >= 0;
            case 5:
               return mapValue.after((Date)rhsValue);
            case 6:
               return mapValue.compareTo((Date)rhsValue) <= 0;
            case 7:
               return mapValue.before((Date)rhsValue);
            case 8:
               return Arrays.asList((Date[])rhsValue).contains(mapValue);
            case 9:
               return !Arrays.asList((Date[])rhsValue).contains(mapValue);
            case 10:
            case 11:
            case 12:
            case 13:
            default:
               Criteria.OUT.log(Level.WARNING, "Unknown comparator recieved {0} for Date datatype", this.comparator);
               return false;
            case 14:
               return this.checkForBetween(mapValue, rhsValue);
            case 15:
               return !this.checkForBetween(mapValue, rhsValue);
         }
      }

      private boolean checkForBetween(Date mapValue, Object value) {
         Date[] between = (Date[])value;
         Arrays.sort((Object[])between);
         Comparable from = between[0];
         Comparable to = between[1];
         return from.compareTo(mapValue) <= 0 && to.compareTo(mapValue) >= 0;
      }

      private boolean matchesForUVH(Object mapValue, Object value) {
         if (0 != this.comparator && 1 != this.comparator && 8 != this.comparator && 9 != this.comparator && value instanceof UniqueValueHolder) {
            throw new IllegalArgumentException(
               "Unsupported QueryConstants " + this.getString(this.comparator) + " received, which cannot be used with " + value.getClass() + ". "
            );
         } else if (mapValue instanceof UniqueValueHolder && value instanceof UniqueValueHolder) {
            switch (this.comparator) {
               case 0:
               case 2:
                  return mapValue.equals(value);
               case 1:
               case 3:
                  return !mapValue.equals(value);
               case 4:
               case 5:
               case 6:
               case 7:
               default:
                  Criteria.OUT.log(Level.WARNING, "Unknown comparator recieved {0} for UniqueValueHolder", this.comparator);
                  return false;
               case 8:
                  return Arrays.asList((Object[])value).contains(mapValue);
               case 9:
                  return !Arrays.asList((Object[])value).contains(mapValue);
            }
         } else {
            switch (this.comparator) {
               case 0:
               case 8:
                  return false;
               case 1:
               case 9:
                  return true;
               case 2:
               case 3:
               case 4:
               case 5:
               case 6:
               case 7:
               default:
                  Criteria.OUT.log(Level.WARNING, "Unknown comparator recieved {0}", this.comparator);
                  return false;
            }
         }
      }

      private boolean matchesForBoolean(Object mapValue, Object rhsValue) {
         Boolean criteriaValue = false;
         if (rhsValue instanceof Boolean) {
            criteriaValue = rhsValue.equals(true);
         } else if (rhsValue instanceof String[]) {
            String[] s = (String[])rhsValue;
            Boolean[] b = new Boolean[s.length];

            for (int i = 0; i < s.length; i++) {
               if (s[i].equalsIgnoreCase("true")) {
                  b[i] = Boolean.TRUE;
               } else {
                  if (!s[i].equals("false")) {
                     return false;
                  }

                  b[i] = Boolean.FALSE;
               }
            }

            rhsValue = b;
         } else if (rhsValue instanceof boolean[]) {
            int lengthOfPrimBoolArr = ((boolean[])rhsValue).length;
            Boolean[] temp = new Boolean[lengthOfPrimBoolArr];
            int index = 0;

            while (lengthOfPrimBoolArr-- > 0) {
               Array.set(temp, index, ((boolean[])rhsValue)[index++]);
            }

            rhsValue = temp;
         }

         switch (this.comparator) {
            case 0:
            case 2:
               return mapValue.equals(criteriaValue);
            case 1:
            case 3:
               return !mapValue.equals(criteriaValue);
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               Criteria.OUT.log(Level.WARNING, "Unknown comparator recieved {0} for Boolean column", this.comparator);
               return false;
            case 8:
               return Arrays.asList((Object[])rhsValue).contains(mapValue);
            case 9:
               return !Arrays.asList((Object[])rhsValue).contains(mapValue);
         }
      }

      private void transformValueAsTypeSpecific() {
         try {
            if (this.column.getDataType() != null) {
               if (this.value instanceof Column) {
                  return;
               }

               if (this.comparator != 14 && this.comparator != 15 && this.comparator != 8 && this.comparator != 9) {
                  if (this.column.getDataType().equals("DATE") && this.value instanceof Date) {
                     SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                     this.value = sdf.format(this.value);
                  }

                  this.value = MetaDataUtil.convert(this.value == null ? null : this.value.toString(), this.column.getDataType());
               } else {
                  this.value = MetaDataUtil.convertArray(this.value, this.column.getDataType());
               }
            }
         } catch (MetaDataException var2) {
            throw new IllegalArgumentException("Exception while converting value " + this.value + " into it's column type " + this.column.getDataType(), var2);
         }
      }

      @Override
      public String toString() {
         StringBuffer buf = new StringBuffer();
         buf.append(this.column.toString());
         String comparatorStr = this.getString(this.comparator);
         String valueStr = null;
         if (this.comparator != 8 && this.comparator != 9 && this.comparator != 14 && this.comparator != 15) {
            if (this.value instanceof Column) {
               valueStr = this.value.toString();
            } else {
               valueStr = "'" + String.valueOf(this.value) + "'";
               if (this.value == null) {
                  if (this.comparator == 1) {
                     valueStr = " IS NOT NULL ";
                  } else if (this.comparator == 0 || this.comparator == 2) {
                     valueStr = " IS NULL ";
                  } else if (this.comparator != 1 && this.comparator != 3) {
                     valueStr = " NULL ";
                  } else {
                     valueStr = " IS NOT NULL ";
                  }
               }
            }
         } else if (this.value == null) {
            if (this.comparator == 9) {
               valueStr = "( not null )";
            } else {
               valueStr = "( null )";
            }
         } else {
            int valLength = 0;

            try {
               if (this.value instanceof Column) {
                  valueStr = "(" + this.value.toString() + ")";
               } else {
                  valLength = Array.getLength(this.value);
                  StringBuffer valueBuf = new StringBuffer();
                  valueBuf.append("(");
                  if (valLength == 0) {
                     valueBuf.append("NULL");
                  }

                  for (int i = 0; i < valLength; i++) {
                     if (i != 0) {
                        valueBuf.append(",");
                     }

                     Object currVal = Array.get(this.value, i);
                     if (currVal == null) {
                        valueBuf.append("NULL");
                     } else {
                        valueBuf.append("'").append(currVal.toString()).append("'");
                     }
                  }

                  valueBuf.append(")");
                  valueStr = valueBuf.toString();
               }
            } catch (IllegalArgumentException var8) {
               valueStr = "(<IMPROPER ARRAY VALUE FOR IN/NOT_IN COMPARATOR>)";
            }
         }

         if (this.value != null || this.comparator != 1 && this.comparator != 0) {
            buf.append(comparatorStr);
         }

         buf.append(valueStr);
         return buf.toString();
      }

      protected String getString(int comparator) {
         switch (comparator) {
            case 0:
               return " = ";
            case 1:
               return " != ";
            case 2:
               return " LIKE ";
            case 3:
               return " NOT LIKE ";
            case 4:
               return " >= ";
            case 5:
               return " > ";
            case 6:
               return " <= ";
            case 7:
               return " < ";
            case 8:
               return " IN ";
            case 9:
               return " NOT IN ";
            case 10:
               return " STARTS WITH ";
            case 11:
               return " END_WITH ";
            case 12:
               return " CONTAINS ";
            case 13:
               return " NOT CONTAINS ";
            case 14:
               return " BETWEEN ";
            case 15:
               return " NOT BETWEEN ";
            case 16:
            case 17:
            case 18:
            case 19:
            default:
               return null;
            case 20:
               return " BEGIN_WITH ";
            case 21:
               return " FINISH_WITH ";
            case 22:
               return " CONSISTS_OF ";
            case 23:
               return " NOT_CONSISTS_OF ";
         }
      }

      @Override
      public void writeExternal(ObjectOutput out) throws IOException {
         this.column.writeExternal(out);
         if (this.value instanceof QueryConstants.PreparedStmtConstRepr) {
            out.writeObject("QueryConstants.PreparedStmtConstRepr");
         } else {
            out.writeObject(this.value);
         }

         out.writeInt(this.comparator);
         out.writeBoolean(this.caseSensitive);
      }

      @Override
      public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
         this.column = new Column();
         this.column.readExternal(in);
         this.value = in.readObject();
         if (this.value.equals("QueryConstants.PreparedStmtConstRepr")) {
            this.value = QueryConstants.PREPARED_STMT_CONST;
         }

         this.comparator = in.readInt();
         this.caseSensitive = in.readBoolean();
      }

      Column column() {
         return this.column;
      }

      int comparator() {
         return this.comparator;
      }

      boolean caseSensitive() {
         return this.caseSensitive;
      }

      Object value() {
         return this.value;
      }
   }
}
