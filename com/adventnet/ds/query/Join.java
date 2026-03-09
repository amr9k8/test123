package com.adventnet.ds.query;

import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;

public class Join implements Cloneable, Externalizable {
   public static final int LEFT_JOIN = 1;
   public static final int INNER_JOIN = 2;
   private String[] referencedTableColumns = null;
   private String[] baseTableColumns = null;
   private String baseTableName = null;
   private String referencedTableName = null;
   private String referencedTableAlias = null;
   private String baseTableAlias = null;
   private int joinType;
   private boolean straightJoin = false;
   private Criteria criteria;
   private int[] baseTableColumnIndices = null;
   private int[] referencedTableColumnIndices = null;
   Table baseTable = null;
   Table referencedTable = null;
   int hashCode = -1;

   public Join() {
   }

   public Join(String baseTableName, String baseTableAlias, String referencedTableName, String referencedTableAlias, Criteria criteria, int joinType) {
      this.baseTableName = baseTableName;
      this.baseTableAlias = baseTableAlias;
      this.referencedTableName = referencedTableName;
      this.referencedTableAlias = referencedTableAlias;
      this.criteria = criteria;
      this.joinType = joinType;
      this.baseTable = this.baseTableAlias == null ? new Table(this.baseTableName) : new Table(this.baseTableName, this.baseTableAlias);
      this.referencedTable = this.referencedTableAlias == null
         ? new Table(this.referencedTableName)
         : new Table(this.referencedTableName, this.referencedTableAlias);
      this.validateJoin();
   }

   public Join(String baseTableName, String referencedTableName, Criteria criteria, int joinType) {
      this(baseTableName, baseTableName, referencedTableName, referencedTableName, criteria, joinType);
   }

   public Join(String baseTableName, String referencedTableName, String[] baseTableColumns, String[] referencedTableColumns, int joinType) {
      this(baseTableName, referencedTableName, baseTableColumns, referencedTableColumns, baseTableName, referencedTableName, joinType);
   }

   public Join(
      String baseTableName,
      String referencedTableName,
      String[] baseTableColumns,
      String[] referencedTableColumns,
      String baseTableAlias,
      String referencedTableAlias,
      int joinType
   ) {
      this.baseTableName = baseTableName;
      this.referencedTableName = referencedTableName;
      this.baseTableColumns = baseTableColumns;
      this.referencedTableColumns = referencedTableColumns;
      this.baseTableAlias = baseTableAlias;
      this.referencedTableAlias = referencedTableAlias;
      this.joinType = joinType;
      this.baseTable = this.baseTableAlias == null ? new Table(this.baseTableName) : new Table(this.baseTableName, this.baseTableAlias);
      this.referencedTable = this.referencedTableAlias == null
         ? new Table(this.referencedTableName)
         : new Table(this.referencedTableName, this.referencedTableAlias);
      this.validateJoin();
   }

   public Join(Table baseTable, Table referencedTable, String[] baseTableColumns, String[] referencedTableColumns, int joinType) {
      this(
         baseTable.getTableName(),
         referencedTable.getTableName(),
         baseTableColumns,
         referencedTableColumns,
         baseTable.getTableAlias(),
         referencedTable.getTableAlias(),
         joinType
      );
      this.baseTable = baseTable;
      this.referencedTable = referencedTable;
   }

   public Join(Table baseTable, Table referencedTable, Criteria ct, int joinType) {
      this(baseTable.getTableName(), baseTable.getTableAlias(), referencedTable.getTableName(), referencedTable.getTableAlias(), ct, joinType);
      this.baseTable = baseTable;
      this.referencedTable = referencedTable;
   }

   public Table getBaseTable() {
      return this.baseTable;
   }

   public String[] getBaseTableColumns() {
      return this.baseTableColumns;
   }

   public String[] getReferencedTableColumns() {
      return this.referencedTableColumns;
   }

   public Table getReferencedTable() {
      return this.referencedTable;
   }

   public int getNumberOfColumns() {
      return this.baseTableColumns.length;
   }

   public String getBaseTableName() {
      return this.baseTableName;
   }

   public String getReferencedTableName() {
      return this.referencedTableName;
   }

   public String getBaseTableColumn(int index) {
      return this.baseTableColumns[index];
   }

   public String getReferencedTableColumn(int index) {
      return this.referencedTableColumns[index];
   }

   public int getJoinType() {
      return this.joinType;
   }

   public String getBaseTableAlias() {
      return this.baseTableAlias;
   }

   public String getReferencedTableAlias() {
      return this.referencedTableAlias;
   }

   public Criteria getCriteria() {
      return this.criteria;
   }

   public void setCriteria(Criteria criteria) {
      this.criteria = criteria;
   }

   public int[] getBaseTableColumnIndices() {
      return this.baseTableColumnIndices;
   }

   public int[] getReferencedTableColumnIndices() {
      return this.referencedTableColumnIndices;
   }

   public void setBaseTableColumnIndices(int[] baseTableColumnIndices) {
      this.baseTableColumnIndices = baseTableColumnIndices;
   }

   public void setReferencedTableColumnIndices(int[] referencedTableColumnIndices) {
      this.referencedTableColumnIndices = referencedTableColumnIndices;
   }

   public void setOptimize(boolean straightJoin) {
      this.straightJoin = straightJoin;
   }

   public boolean isOptimized() {
      return this.straightJoin;
   }

   @Override
   public Object clone() {
      Join clonedJoin = null;
      if (this.criteria != null) {
         clonedJoin = new Join((Table)this.baseTable.clone(), (Table)this.referencedTable.clone(), (Criteria)this.criteria.clone(), this.joinType);
      } else {
         clonedJoin = new Join(
            (Table)this.baseTable.clone(),
            (Table)this.referencedTable.clone(),
            this.cloneArr(this.baseTableColumns),
            this.cloneArr(this.referencedTableColumns),
            this.joinType
         );
      }

      if (this.isOptimized()) {
         clonedJoin.setOptimize(true);
      }

      return clonedJoin;
   }

   private String[] cloneArr(String[] array) {
      String[] newArray = new String[array.length];
      System.arraycopy(array, 0, newArray, 0, array.length);
      return newArray;
   }

   private void validateJoin() {
      if (this.baseTableName != null && this.baseTableAlias != null && this.referencedTableName != null && this.referencedTableAlias != null) {
         if (this.criteria != null || this.baseTableColumns != null && this.referencedTableColumns != null) {
            if (this.joinType != 2 && this.joinType != 1) {
               throw new IllegalArgumentException("No other joinType other than LEFT JOIN or INNER JOIN is allowed.");
            }
         } else {
            throw new IllegalArgumentException("Either Criteria or basetable and referencetable columns should be valid");
         }
      } else {
         throw new IllegalArgumentException("TableNames and AliasNames cannot be null.");
      }
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("Join := ");
      String baseAlias = this.baseTableName;
      buf.append(this.baseTableName);
      if (this.baseTableAlias != null) {
         buf.append(" AS ").append(this.baseTableAlias);
         baseAlias = this.baseTableAlias;
      }

      if (this.joinType == 2) {
         buf.append(" INNER JOIN ");
      } else {
         buf.append(" LEFT JOIN ");
      }

      String referencedAlias = this.referencedTableName;
      buf.append(this.referencedTableName);
      if (this.referencedTableAlias != null) {
         buf.append(" AS ").append(this.referencedTableAlias);
         referencedAlias = this.referencedTableAlias;
      }

      buf.append(" ON ");
      if (this.criteria == null) {
         for (int i = 0; i < this.baseTableColumns.length; i++) {
            if (i != 0) {
               buf.append(" AND ");
            }

            buf.append(baseAlias).append(".").append(this.baseTableColumns[i]);
            buf.append("=");
            buf.append(referencedAlias).append(".").append(this.referencedTableColumns[i]);
         }
      } else {
         buf.append(this.criteria.toString());
      }

      return buf.toString();
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.hashCode(this.baseTableName)
            + this.hashCode(this.referencedTableName)
            + this.hashCode(this.referencedTableAlias)
            + this.hashCode(this.baseTableAlias)
            + this.hashCode(this.baseTableColumns)
            + this.hashCode(this.referencedTableColumns)
            + this.joinType
            + this.hashCode(this.criteria)
            + this.hashCode(this.baseTableColumnIndices)
            + this.hashCode(this.referencedTableColumnIndices);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj != null ? obj.hashCode() : 0;
   }

   private int hashCode(int[] values) {
      int hashCode = 0;
      if (values == null) {
         return 0;
      } else {
         for (int i = 0; i < values.length; i++) {
            hashCode += values[i];
         }

         return hashCode;
      }
   }

   private int hashCode(String[] values) {
      int hashCode = 0;
      if (values == null) {
         return 0;
      } else {
         for (int i = 0; i < values.length; i++) {
            hashCode += this.hashCode(values[i]);
         }

         return hashCode;
      }
   }

   @Override
   public boolean equals(Object obj) {
      Join passedJoin = null;
      if (this == obj) {
         return true;
      } else if (obj instanceof Join) {
         passedJoin = (Join)obj;
         if (!passedJoin.getBaseTableName().equals(this.baseTableName)
            || !passedJoin.getBaseTableAlias().equals(this.baseTableAlias)
            || !passedJoin.getReferencedTableName().equals(this.referencedTableName)
            || !passedJoin.getReferencedTableAlias().equals(this.referencedTableAlias)
            || passedJoin.getJoinType() != this.joinType) {
            return false;
         } else if (this.criteria == null && passedJoin.getCriteria() == null) {
            int size = this.getNumberOfColumns();
            if (this.getNumberOfColumns() == passedJoin.getNumberOfColumns()) {
               for (int i = 0; i < size; i++) {
                  if (!this.getBaseTableColumn(i).equals(passedJoin.getBaseTableColumn(i))) {
                     return false;
                  }

                  if (!this.getReferencedTableColumn(i).equals(passedJoin.getReferencedTableColumn(i))) {
                     return false;
                  }
               }

               return true;
            } else {
               return false;
            }
         } else {
            return passedJoin.getCriteria() != null && this.getCriteria() != null && passedJoin.getCriteria().equals(this.getCriteria());
         }
      } else {
         return false;
      }
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      int size = 0;
      if (this.referencedTableColumns != null) {
         size = this.referencedTableColumns.length;
         out.writeInt(size);

         for (int i = 0; i < size; i++) {
            out.writeUTF(this.referencedTableColumns[i]);
         }
      } else {
         out.writeInt(size);
      }

      int var5 = 0;
      if (this.baseTableColumns != null) {
         var5 = this.baseTableColumns.length;
         out.writeInt(var5);

         for (int i = 0; i < var5; i++) {
            out.writeUTF(this.baseTableColumns[i]);
         }
      } else {
         out.writeInt(var5);
      }

      out.writeUTF(this.baseTableName);
      out.writeUTF(this.referencedTableName);
      out.writeUTF(this.referencedTableAlias);
      out.writeUTF(this.baseTableAlias);
      out.writeInt(this.joinType);
      if (this.criteria != null) {
         out.writeInt(1);
         this.criteria.writeExternal(out);
      } else {
         out.writeInt(0);
      }

      int var7 = 0;
      if (this.baseTableColumnIndices != null) {
         var7 = this.baseTableColumnIndices.length;
         out.writeInt(var7);

         for (int i = 0; i < var7; i++) {
            out.writeInt(this.baseTableColumnIndices[i]);
         }
      } else {
         out.writeInt(var7);
      }

      int var9 = 0;
      if (this.referencedTableColumnIndices != null) {
         var9 = this.referencedTableColumnIndices.length;
         out.writeInt(var9);

         for (int i = 0; i < var9; i++) {
            out.writeInt(this.referencedTableColumnIndices[i]);
         }
      } else {
         out.writeInt(var9);
      }
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      int size = in.readInt();
      if (size != 0) {
         this.referencedTableColumns = new String[size];

         for (int i = 0; i < size; i++) {
            this.referencedTableColumns[i] = in.readUTF();
         }
      }

      size = in.readInt();
      if (size != 0) {
         this.baseTableColumns = new String[size];

         for (int i = 0; i < size; i++) {
            this.baseTableColumns[i] = in.readUTF();
         }
      }

      this.baseTableName = in.readUTF();
      this.referencedTableName = in.readUTF();
      this.referencedTableAlias = in.readUTF();
      this.baseTableAlias = in.readUTF();
      this.joinType = in.readInt();
      this.baseTable = this.baseTableAlias == null ? new Table(this.baseTableName) : new Table(this.baseTableName, this.baseTableAlias);
      this.referencedTable = this.referencedTableAlias == null
         ? new Table(this.referencedTableName)
         : new Table(this.referencedTableName, this.referencedTableAlias);
      int critInt = in.readInt();
      if (critInt == 1) {
         this.criteria = new Criteria();
         this.criteria.readExternal(in);
      }

      size = in.readInt();
      if (size != 0) {
         this.baseTableColumnIndices = new int[size];

         for (int i = 0; i < size; i++) {
            this.baseTableColumnIndices[i] = in.readInt();
         }
      }

      size = in.readInt();
      if (size != 0) {
         this.referencedTableColumnIndices = new int[size];

         for (int i = 0; i < size; i++) {
            this.referencedTableColumnIndices[i] = in.readInt();
         }
      }
   }
}
