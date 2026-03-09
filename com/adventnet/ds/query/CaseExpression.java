package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.zoho.mickey.api.DataTypeUtil;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class CaseExpression extends Column {
   public static final String DUMMY_COLUMN = "<DUMMY_COLUMN>";
   private Object elseVal = null;
   private List<CaseExpression.WhenExpr> whenExpressions = new ArrayList<>();
   private Criteria expr = null;
   private int valType = -1;
   boolean useAddWhen_WO_Criteria = false;
   boolean useAddWhen_With_Criteria = false;
   Column caseColumn = null;

   public CaseExpression(String columnAlias) {
      super(null, "<DUMMY_COLUMN>");
      this.setColumnAlias(columnAlias);
      this.useAddWhen_With_Criteria = true;
   }

   public CaseExpression(String tableAlias, String columnName, String columnAlias) {
      super(tableAlias, columnName, columnAlias);
      this.caseColumn = Column.getColumn(tableAlias, columnName);
      this.useAddWhen_WO_Criteria = true;
   }

   public CaseExpression(Criteria expr, String columnAlias) {
      super(null, "<DUMMY_COLUMN>");
      this.expr = expr;
      this.setColumnAlias(columnAlias);
      this.useAddWhen_WO_Criteria = true;
   }

   public void addWhen(Object expr, Object value) throws IllegalArgumentException {
      if (this.useAddWhen_With_Criteria) {
         throw new IllegalArgumentException("Conditional WHEN statement not allowed for CASE with Criteria");
      } else {
         this.addExpr(expr, value);
      }
   }

   public void addWhen(Criteria expr, Object value) throws IllegalArgumentException {
      if (this.expr == null && !this.useAddWhen_WO_Criteria) {
         this.addExpr(expr, value);
      } else {
         throw new IllegalArgumentException("Conditional WHEN statement not allowed for CASE with Criteria");
      }
   }

   public void elseVal(Object resultVal) throws IllegalArgumentException {
      if (this.whenExpressions != null && !this.whenExpressions.isEmpty()) {
         Object objValue = resultVal;
         if (resultVal instanceof String && ((String)resultVal).contains("\\")) {
            objValue = ((String)resultVal).replace("\\", "\\\\");
         }

         this.elseVal = objValue;
      } else {
         throw new IllegalArgumentException("Else can be added only after WHEN");
      }
   }

   public Object getElseVal() {
      return this.elseVal;
   }

   @Override
   public int getType() {
      return this.valType;
   }

   public List<CaseExpression.WhenExpr> getWhenExpressions() {
      return this.whenExpressions;
   }

   public Criteria getExpr() {
      return this.expr;
   }

   public Column getCaseColumn() {
      return this.caseColumn;
   }

   @Override
   public String toString() {
      StringBuilder buff = new StringBuilder("CASE ");
      String columnName = this.getColumnName();
      if (!columnName.equals("<DUMMY_COLUMN>")) {
         buff.append(columnName);
      }

      buff.append("(");

      for (CaseExpression.WhenExpr whenExpr : this.whenExpressions) {
         buff.append("WHEN ");
         buff.append(whenExpr.expr);
         buff.append(" THEN ");
         buff.append(whenExpr.value);
      }

      if (this.elseVal != null) {
         buff.append(" ELSE ");
         buff.append(this.elseVal);
      }

      buff.append(" ) AS ");
      buff.append(this.getColumnAlias());
      return buff.toString();
   }

   @Override
   public int hashCode() {
      return super.hashCode() + Objects.hash(this.elseVal, this.expr, this.useAddWhen_With_Criteria, this.useAddWhen_WO_Criteria, this.whenExpressions);
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == this) {
         return true;
      } else if (obj instanceof CaseExpression) {
         CaseExpression ce = (CaseExpression)obj;
         boolean bool = super.equals(obj);
         bool &= Objects.equals(this.elseVal, ce.elseVal);
         bool &= Objects.equals(this.expr, ce.expr);
         bool &= this.useAddWhen_With_Criteria == ce.useAddWhen_With_Criteria;
         bool &= this.useAddWhen_WO_Criteria == ce.useAddWhen_WO_Criteria;
         return bool & this.whenExpressions.containsAll(ce.whenExpressions);
      } else {
         return false;
      }
   }

   private void addExpr(Object expr, Object value) throws IllegalArgumentException {
      this.whenExpressions.add(new CaseExpression.WhenExpr(expr, value));
   }

   public void validateValue(Object value) throws IllegalArgumentException {
      if (value != null) {
         if (!(value instanceof Number) && !(value instanceof String) && !(value instanceof Boolean) && !(value instanceof Column)) {
            throw new IllegalArgumentException("Only Numeric and String values allowed");
         } else {
            int newValType = this.findValType(value);
            int newValBaseType = newValType;
            if (value instanceof Column) {
               String datatype = ((Column)value).getDataType();
               if (datatype != null && DataTypeUtil.isEDT(datatype)) {
                  newValBaseType = DataTypeUtil.getJavaSQLType(datatype);
               }
            }

            if (this.valType == -1) {
               this.valType = newValType;
            } else if (this.valType != newValType) {
               int valBaseType = this.valType;
               if (DataTypeUtil.isEDT(this.valType)) {
                  valBaseType = DataTypeUtil.getJavaSQLType(DataTypeManager.getDataTypeDefinition(this.valType).getBaseType());
               }

               if (valBaseType != newValBaseType) {
                  throw new IllegalArgumentException("Result values should be of same type");
               }
            }
         }
      }
   }

   private int findValType(Object value) throws IllegalArgumentException {
      if (value instanceof String) {
         return 12;
      } else if (value instanceof Integer) {
         return 4;
      } else if (value instanceof Long) {
         return -5;
      } else if (value instanceof Float) {
         return 6;
      } else if (value instanceof Double) {
         return 8;
      } else if (value instanceof Boolean) {
         return 16;
      } else if (value instanceof BigDecimal) {
         return 3;
      } else if (value instanceof Column) {
         return ((Column)value).getType();
      } else {
         throw new IllegalArgumentException("Unknown value type specified " + value.getClass().getName());
      }
   }

   public static class WhenExpr {
      Object expr;
      Object value;

      WhenExpr(Object expr, Object value) {
         this.expr = expr;
         Object objValue = value;
         if (value instanceof String && ((String)value).contains("\\")) {
            objValue = ((String)value).replace("\\", "\\\\");
         }

         this.value = objValue;
      }

      public Object getExpr() {
         return this.expr;
      }

      public Object getValue() {
         return this.value;
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.expr, this.value);
      }

      @Override
      public boolean equals(Object obj) {
         if (obj == this) {
            return true;
         } else if (!(obj instanceof CaseExpression.WhenExpr)) {
            return false;
         } else {
            CaseExpression.WhenExpr we = (CaseExpression.WhenExpr)obj;
            return Objects.equals(this.expr, we.expr) && Objects.equals(this.value, we.value);
         }
      }
   }
}
