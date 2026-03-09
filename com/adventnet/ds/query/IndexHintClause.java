package com.adventnet.ds.query;

import com.adventnet.ds.query.util.QueryUtil;
import java.util.ArrayList;
import java.util.List;

public class IndexHintClause implements Cloneable {
   private IndexHintClause.IndexHint idxHint = null;
   private List<String> indexes = new ArrayList<>();
   private SelectQuery.Clause idxHintFor = null;
   private boolean isKey = false;

   public IndexHintClause(IndexHintClause.IndexHint idxHint, List<String> idxList) {
      this(idxHint, idxList, null);
   }

   public IndexHintClause(IndexHintClause.IndexHint idxHint, List<String> idxList, SelectQuery.Clause idxHintFor) {
      this.idxHint = idxHint;
      this.indexes = idxList;
      this.idxHintFor = idxHintFor;
   }

   public IndexHintClause(IndexHintClause.IndexHint idxHint, List<String> idxList, boolean isKey) {
      this(idxHint, idxList, null, isKey);
   }

   public IndexHintClause(IndexHintClause.IndexHint idxHint, List<String> idxList, SelectQuery.Clause idxHintFor, boolean isKey) {
      this(idxHint, idxList, idxHintFor);
      this.isKey = isKey;
   }

   public boolean isKey() {
      return this.isKey;
   }

   public IndexHintClause.IndexHint getIndexHint() {
      return this.idxHint;
   }

   public SelectQuery.Clause getIndexHintFor() {
      return this.idxHintFor;
   }

   public List<String> getIndexes() {
      return this.indexes;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      IndexHintClause idxHint = (IndexHintClause)super.clone();
      idxHint.indexes = new ArrayList<>(this.indexes);
      return idxHint;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("\n\t\t<IndexHintConstants>" + this.idxHint + "</IndexHintConstants>");
      buf.append("\n\t\t<IndexHintFor>" + this.idxHintFor + "</IndexHintFor>");
      buf.append("\n\t\t<IndexNameList>" + this.indexes + "</IndexNameList>");
      return buf.toString();
   }

   @Override
   public boolean equals(Object object) {
      if (object == null) {
         return false;
      } else if (this == object) {
         return true;
      } else if (!(object instanceof IndexHintClause)) {
         return false;
      } else {
         IndexHintClause hintClause = (IndexHintClause)object;
         if (!hintClause.getIndexHint().equals(this.idxHint)
            || hintClause.isKey() != this.isKey
            || !QueryUtil.compareList(hintClause.getIndexes(), this.indexes, true)) {
            return false;
         } else {
            return (hintClause.getIndexHintFor() == null || this.idxHintFor != null) && (hintClause.getIndexHintFor() != null || this.idxHintFor == null)
               ? hintClause.getIndexHintFor() == null || this.idxHintFor == null || hintClause.getIndexHintFor().equals(this.idxHintFor)
               : false;
         }
      }
   }

   @Override
   public int hashCode() {
      return this.idxHint.hashCode()
         + (this.idxHintFor != null ? 2 * this.idxHintFor.hashCode() : 0)
         + (this.indexes != null ? 3 * this.indexes.hashCode() : 0);
   }

   public static enum IndexHint {
      USE("use"),
      IGNORE("ignore"),
      FORCE("force");

      String indexHint = null;

      private IndexHint(String hint) {
         this.indexHint = hint;
      }

      public boolean equals(String hint) {
         return this.indexHint.equalsIgnoreCase(hint);
      }
   }
}
