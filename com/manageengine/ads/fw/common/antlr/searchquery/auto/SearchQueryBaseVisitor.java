package com.manageengine.ads.fw.common.antlr.searchquery.auto;

import org.antlr.v4.runtime.tree.AbstractParseTreeVisitor;

public class SearchQueryBaseVisitor<T> extends AbstractParseTreeVisitor<T> implements SearchQueryVisitor<T> {
   @Override
   public T visitQuery(SearchQueryParser.QueryContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitExpression(SearchQueryParser.ExpressionContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitRegCriteria(SearchQueryParser.RegCriteriaContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitRangeCriteria(SearchQueryParser.RangeCriteriaContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitRangeKey(SearchQueryParser.RangeKeyContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitRangeBound(SearchQueryParser.RangeBoundContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitOperator(SearchQueryParser.OperatorContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitLeftPar(SearchQueryParser.LeftParContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitRightPar(SearchQueryParser.RightParContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitKey(SearchQueryParser.KeyContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitComparator(SearchQueryParser.ComparatorContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitValue(SearchQueryParser.ValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitDefaultValue(SearchQueryParser.DefaultValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitQuotedValue(SearchQueryParser.QuotedValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitUnQuotedValue(SearchQueryParser.UnQuotedValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitDefaultQuotedValue(SearchQueryParser.DefaultQuotedValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }

   @Override
   public T visitDefaultUnQuotedValue(SearchQueryParser.DefaultUnQuotedValueContext ctx) {
      return (T)this.visitChildren(ctx);
   }
}
