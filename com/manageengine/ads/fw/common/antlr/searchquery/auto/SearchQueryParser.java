package com.manageengine.ads.fw.common.antlr.searchquery.auto;

import java.util.List;
import org.antlr.v4.runtime.NoViableAltException;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.RuntimeMetaData;
import org.antlr.v4.runtime.TokenStream;
import org.antlr.v4.runtime.Vocabulary;
import org.antlr.v4.runtime.VocabularyImpl;
import org.antlr.v4.runtime.atn.ATN;
import org.antlr.v4.runtime.atn.ATNDeserializer;
import org.antlr.v4.runtime.atn.ParserATNSimulator;
import org.antlr.v4.runtime.atn.PredictionContextCache;
import org.antlr.v4.runtime.dfa.DFA;
import org.antlr.v4.runtime.tree.ParseTreeListener;
import org.antlr.v4.runtime.tree.ParseTreeVisitor;
import org.antlr.v4.runtime.tree.TerminalNode;

public class SearchQueryParser extends Parser {
   protected static final DFA[] _decisionToDFA;
   protected static final PredictionContextCache _sharedContextCache = new PredictionContextCache();
   public static final int GT = 1;
   public static final int GTE = 2;
   public static final int LT = 3;
   public static final int LTE = 4;
   public static final int EQ = 5;
   public static final int NEQ = 6;
   public static final int LPAR = 7;
   public static final int RPAR = 8;
   public static final int LSQR = 9;
   public static final int RSQR = 10;
   public static final int AND = 11;
   public static final int OR = 12;
   public static final int NOT = 13;
   public static final int TO = 14;
   public static final int CONTAINS = 15;
   public static final int NOT_CONTAINS = 16;
   public static final int NUMS = 17;
   public static final int ALPHANUMERIC = 18;
   public static final int UNQUOTED_VALUE = 19;
   public static final int DOUBLE_QUOTED_VALUE = 20;
   public static final int WS_SKIP = 21;
   public static final int RULE_query = 0;
   public static final int RULE_expression = 1;
   public static final int RULE_regCriteria = 2;
   public static final int RULE_rangeCriteria = 3;
   public static final int RULE_rangeKey = 4;
   public static final int RULE_rangeBound = 5;
   public static final int RULE_operator = 6;
   public static final int RULE_leftPar = 7;
   public static final int RULE_rightPar = 8;
   public static final int RULE_key = 9;
   public static final int RULE_comparator = 10;
   public static final int RULE_value = 11;
   public static final int RULE_defaultValue = 12;
   public static final int RULE_quotedValue = 13;
   public static final int RULE_unQuotedValue = 14;
   public static final int RULE_defaultQuotedValue = 15;
   public static final int RULE_defaultUnQuotedValue = 16;
   public static final String[] ruleNames = makeRuleNames();
   private static final String[] _LITERAL_NAMES = makeLiteralNames();
   private static final String[] _SYMBOLIC_NAMES = makeSymbolicNames();
   public static final Vocabulary VOCABULARY = new VocabularyImpl(_LITERAL_NAMES, _SYMBOLIC_NAMES);
   @Deprecated
   public static final String[] tokenNames = new String[_SYMBOLIC_NAMES.length];
   public static final String _serializedATN = "\u0003悋Ꜫ脳맭䅼㯧瞆奤\u0003\u0017z\u0004\u0002\t\u0002\u0004\u0003\t\u0003\u0004\u0004\t\u0004\u0004\u0005\t\u0005\u0004\u0006\t\u0006\u0004\u0007\t\u0007\u0004\b\t\b\u0004\t\t\t\u0004\n\t\n\u0004\u000b\t\u000b\u0004\f\t\f\u0004\r\t\r\u0004\u000e\t\u000e\u0004\u000f\t\u000f\u0004\u0010\t\u0010\u0004\u0011\t\u0011\u0004\u0012\t\u0012\u0003\u0002\u0003\u0002\u0003\u0002\u0003\u0003\u0003\u0003\u0005\u0003*\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u0003/\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u00037\n\u0003\u0005\u00039\n\u0003\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0005\u0004@\n\u0004\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0005\u0005Z\n\u0005\u0003\u0006\u0003\u0006\u0003\u0007\u0003\u0007\u0003\b\u0003\b\u0003\t\u0003\t\u0003\n\u0003\n\u0003\u000b\u0003\u000b\u0003\f\u0003\f\u0003\r\u0003\r\u0005\rl\n\r\u0003\u000e\u0003\u000e\u0005\u000ep\n\u000e\u0003\u000f\u0003\u000f\u0003\u0010\u0003\u0010\u0003\u0011\u0003\u0011\u0003\u0012\u0003\u0012\u0003\u0012\u0002\u0002\u0013\u0002\u0004\u0006\b\n\f\u000e\u0010\u0012\u0014\u0016\u0018\u001a\u001c\u001e \"\u0002\u0006\u0003\u0002\u0013\u0016\u0003\u0002\r\u000f\u0004\u0002\u0003\b\u0011\u0012\u0003\u0002\u0013\u0015\u0002q\u0002$\u0003\u0002\u0002\u0002\u00048\u0003\u0002\u0002\u0002\u0006?\u0003\u0002\u0002\u0002\bY\u0003\u0002\u0002\u0002\n[\u0003\u0002\u0002\u0002\f]\u0003\u0002\u0002\u0002\u000e_\u0003\u0002\u0002\u0002\u0010a\u0003\u0002\u0002\u0002\u0012c\u0003\u0002\u0002\u0002\u0014e\u0003\u0002\u0002\u0002\u0016g\u0003\u0002\u0002\u0002\u0018k\u0003\u0002\u0002\u0002\u001ao\u0003\u0002\u0002\u0002\u001cq\u0003\u0002\u0002\u0002\u001es\u0003\u0002\u0002\u0002 u\u0003\u0002\u0002\u0002\"w\u0003\u0002\u0002\u0002$%\u0005\u0004\u0003\u0002%&\u0007\u0002\u0002\u0003&\u0003\u0003\u0002\u0002\u0002'*\u0005\u0006\u0004\u0002(*\u0005\b\u0005\u0002)'\u0003\u0002\u0002\u0002)(\u0003\u0002\u0002\u0002*.\u0003\u0002\u0002\u0002+,\u0005\u000e\b\u0002,-\u0005\u0004\u0003\u0002-/\u0003\u0002\u0002\u0002.+\u0003\u0002\u0002\u0002./\u0003\u0002\u0002\u0002/9\u0003\u0002\u0002\u000201\u0005\u0010\t\u000212\u0005\u0004\u0003\u000226\u0005\u0012\n\u000234\u0005\u000e\b\u000245\u0005\u0004\u0003\u000257\u0003\u0002\u0002\u000263\u0003\u0002\u0002\u000267\u0003\u0002\u0002\u000279\u0003\u0002\u0002\u00028)\u0003\u0002\u0002\u000280\u0003\u0002\u0002\u00029\u0005\u0003\u0002\u0002\u0002:;\u0005\u0014\u000b\u0002;<\u0005\u0016\f\u0002<=\u0005\u0018\r\u0002=@\u0003\u0002\u0002\u0002>@\u0005\u001a\u000e\u0002?:\u0003\u0002\u0002\u0002?>\u0003\u0002\u0002\u0002@\u0007\u0003\u0002\u0002\u0002AB\u0005\n\u0006\u0002BC\u0007\u0007\u0002\u0002CD\u0007\u000b\u0002\u0002DE\u0005\f\u0007\u0002EF\u0007\u0010\u0002\u0002FG\u0005\f\u0007\u0002GH\u0007\f\u0002\u0002HZ\u0003\u0002\u0002\u0002IJ\u0005\n\u0006\u0002JK\u0007\u0011\u0002\u0002KL\u0007\u000b\u0002\u0002LM\u0005\f\u0007\u0002MN\u0007\u0010\u0002\u0002NO\u0005\f\u0007\u0002OP\u0007\f\u0002\u0002PZ\u0003\u0002\u0002\u0002QR\u0005\n\u0006\u0002RS\u0007\u0012\u0002\u0002ST\u0007\u000b\u0002\u0002TU\u0005\f\u0007\u0002UV\u0007\u0010\u0002\u0002VW\u0005\f\u0007\u0002WX\u0007\f\u0002\u0002XZ\u0003\u0002\u0002\u0002YA\u0003\u0002\u0002\u0002YI\u0003\u0002\u0002\u0002YQ\u0003\u0002\u0002\u0002Z\t\u0003\u0002\u0002\u0002[\\\u0007\u0014\u0002\u0002\\\u000b\u0003\u0002\u0002\u0002]^\t\u0002\u0002\u0002^\r\u0003\u0002\u0002\u0002_`\t\u0003\u0002\u0002`\u000f\u0003\u0002\u0002\u0002ab\u0007\t\u0002\u0002b\u0011\u0003\u0002\u0002\u0002cd\u0007\n\u0002\u0002d\u0013\u0003\u0002\u0002\u0002ef\u0007\u0014\u0002\u0002f\u0015\u0003\u0002\u0002\u0002gh\t\u0004\u0002\u0002h\u0017\u0003\u0002\u0002\u0002il\u0005\u001c\u000f\u0002jl\u0005\u001e\u0010\u0002ki\u0003\u0002\u0002\u0002kj\u0003\u0002\u0002\u0002l\u0019\u0003\u0002\u0002\u0002mp\u0005 \u0011\u0002np\u0005\"\u0012\u0002om\u0003\u0002\u0002\u0002on\u0003\u0002\u0002\u0002p\u001b\u0003\u0002\u0002\u0002qr\u0007\u0016\u0002\u0002r\u001d\u0003\u0002\u0002\u0002st\t\u0005\u0002\u0002t\u001f\u0003\u0002\u0002\u0002uv\u0007\u0016\u0002\u0002v!\u0003\u0002\u0002\u0002wx\t\u0005\u0002\u0002x#\u0003\u0002\u0002\u0002\n).68?Yko";
   public static final ATN _ATN;

   private static String[] makeRuleNames() {
      return new String[]{
         "query",
         "expression",
         "regCriteria",
         "rangeCriteria",
         "rangeKey",
         "rangeBound",
         "operator",
         "leftPar",
         "rightPar",
         "key",
         "comparator",
         "value",
         "defaultValue",
         "quotedValue",
         "unQuotedValue",
         "defaultQuotedValue",
         "defaultUnQuotedValue"
      };
   }

   private static String[] makeLiteralNames() {
      return new String[]{null, "'>'", "'>='", "'<'", "'<='", "'='", "'!='", "'('", "')'", "'['", "']'", null, null, null, null, "'contains'"};
   }

   private static String[] makeSymbolicNames() {
      return new String[]{
         null,
         "GT",
         "GTE",
         "LT",
         "LTE",
         "EQ",
         "NEQ",
         "LPAR",
         "RPAR",
         "LSQR",
         "RSQR",
         "AND",
         "OR",
         "NOT",
         "TO",
         "CONTAINS",
         "NOT_CONTAINS",
         "NUMS",
         "ALPHANUMERIC",
         "UNQUOTED_VALUE",
         "DOUBLE_QUOTED_VALUE",
         "WS_SKIP"
      };
   }

   @Deprecated
   public String[] getTokenNames() {
      return tokenNames;
   }

   public Vocabulary getVocabulary() {
      return VOCABULARY;
   }

   public String getGrammarFileName() {
      return "SearchQuery.g4";
   }

   public String[] getRuleNames() {
      return ruleNames;
   }

   public String getSerializedATN() {
      return "\u0003悋Ꜫ脳맭䅼㯧瞆奤\u0003\u0017z\u0004\u0002\t\u0002\u0004\u0003\t\u0003\u0004\u0004\t\u0004\u0004\u0005\t\u0005\u0004\u0006\t\u0006\u0004\u0007\t\u0007\u0004\b\t\b\u0004\t\t\t\u0004\n\t\n\u0004\u000b\t\u000b\u0004\f\t\f\u0004\r\t\r\u0004\u000e\t\u000e\u0004\u000f\t\u000f\u0004\u0010\t\u0010\u0004\u0011\t\u0011\u0004\u0012\t\u0012\u0003\u0002\u0003\u0002\u0003\u0002\u0003\u0003\u0003\u0003\u0005\u0003*\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u0003/\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u00037\n\u0003\u0005\u00039\n\u0003\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0005\u0004@\n\u0004\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0005\u0005Z\n\u0005\u0003\u0006\u0003\u0006\u0003\u0007\u0003\u0007\u0003\b\u0003\b\u0003\t\u0003\t\u0003\n\u0003\n\u0003\u000b\u0003\u000b\u0003\f\u0003\f\u0003\r\u0003\r\u0005\rl\n\r\u0003\u000e\u0003\u000e\u0005\u000ep\n\u000e\u0003\u000f\u0003\u000f\u0003\u0010\u0003\u0010\u0003\u0011\u0003\u0011\u0003\u0012\u0003\u0012\u0003\u0012\u0002\u0002\u0013\u0002\u0004\u0006\b\n\f\u000e\u0010\u0012\u0014\u0016\u0018\u001a\u001c\u001e \"\u0002\u0006\u0003\u0002\u0013\u0016\u0003\u0002\r\u000f\u0004\u0002\u0003\b\u0011\u0012\u0003\u0002\u0013\u0015\u0002q\u0002$\u0003\u0002\u0002\u0002\u00048\u0003\u0002\u0002\u0002\u0006?\u0003\u0002\u0002\u0002\bY\u0003\u0002\u0002\u0002\n[\u0003\u0002\u0002\u0002\f]\u0003\u0002\u0002\u0002\u000e_\u0003\u0002\u0002\u0002\u0010a\u0003\u0002\u0002\u0002\u0012c\u0003\u0002\u0002\u0002\u0014e\u0003\u0002\u0002\u0002\u0016g\u0003\u0002\u0002\u0002\u0018k\u0003\u0002\u0002\u0002\u001ao\u0003\u0002\u0002\u0002\u001cq\u0003\u0002\u0002\u0002\u001es\u0003\u0002\u0002\u0002 u\u0003\u0002\u0002\u0002\"w\u0003\u0002\u0002\u0002$%\u0005\u0004\u0003\u0002%&\u0007\u0002\u0002\u0003&\u0003\u0003\u0002\u0002\u0002'*\u0005\u0006\u0004\u0002(*\u0005\b\u0005\u0002)'\u0003\u0002\u0002\u0002)(\u0003\u0002\u0002\u0002*.\u0003\u0002\u0002\u0002+,\u0005\u000e\b\u0002,-\u0005\u0004\u0003\u0002-/\u0003\u0002\u0002\u0002.+\u0003\u0002\u0002\u0002./\u0003\u0002\u0002\u0002/9\u0003\u0002\u0002\u000201\u0005\u0010\t\u000212\u0005\u0004\u0003\u000226\u0005\u0012\n\u000234\u0005\u000e\b\u000245\u0005\u0004\u0003\u000257\u0003\u0002\u0002\u000263\u0003\u0002\u0002\u000267\u0003\u0002\u0002\u000279\u0003\u0002\u0002\u00028)\u0003\u0002\u0002\u000280\u0003\u0002\u0002\u00029\u0005\u0003\u0002\u0002\u0002:;\u0005\u0014\u000b\u0002;<\u0005\u0016\f\u0002<=\u0005\u0018\r\u0002=@\u0003\u0002\u0002\u0002>@\u0005\u001a\u000e\u0002?:\u0003\u0002\u0002\u0002?>\u0003\u0002\u0002\u0002@\u0007\u0003\u0002\u0002\u0002AB\u0005\n\u0006\u0002BC\u0007\u0007\u0002\u0002CD\u0007\u000b\u0002\u0002DE\u0005\f\u0007\u0002EF\u0007\u0010\u0002\u0002FG\u0005\f\u0007\u0002GH\u0007\f\u0002\u0002HZ\u0003\u0002\u0002\u0002IJ\u0005\n\u0006\u0002JK\u0007\u0011\u0002\u0002KL\u0007\u000b\u0002\u0002LM\u0005\f\u0007\u0002MN\u0007\u0010\u0002\u0002NO\u0005\f\u0007\u0002OP\u0007\f\u0002\u0002PZ\u0003\u0002\u0002\u0002QR\u0005\n\u0006\u0002RS\u0007\u0012\u0002\u0002ST\u0007\u000b\u0002\u0002TU\u0005\f\u0007\u0002UV\u0007\u0010\u0002\u0002VW\u0005\f\u0007\u0002WX\u0007\f\u0002\u0002XZ\u0003\u0002\u0002\u0002YA\u0003\u0002\u0002\u0002YI\u0003\u0002\u0002\u0002YQ\u0003\u0002\u0002\u0002Z\t\u0003\u0002\u0002\u0002[\\\u0007\u0014\u0002\u0002\\\u000b\u0003\u0002\u0002\u0002]^\t\u0002\u0002\u0002^\r\u0003\u0002\u0002\u0002_`\t\u0003\u0002\u0002`\u000f\u0003\u0002\u0002\u0002ab\u0007\t\u0002\u0002b\u0011\u0003\u0002\u0002\u0002cd\u0007\n\u0002\u0002d\u0013\u0003\u0002\u0002\u0002ef\u0007\u0014\u0002\u0002f\u0015\u0003\u0002\u0002\u0002gh\t\u0004\u0002\u0002h\u0017\u0003\u0002\u0002\u0002il\u0005\u001c\u000f\u0002jl\u0005\u001e\u0010\u0002ki\u0003\u0002\u0002\u0002kj\u0003\u0002\u0002\u0002l\u0019\u0003\u0002\u0002\u0002mp\u0005 \u0011\u0002np\u0005\"\u0012\u0002om\u0003\u0002\u0002\u0002on\u0003\u0002\u0002\u0002p\u001b\u0003\u0002\u0002\u0002qr\u0007\u0016\u0002\u0002r\u001d\u0003\u0002\u0002\u0002st\t\u0005\u0002\u0002t\u001f\u0003\u0002\u0002\u0002uv\u0007\u0016\u0002\u0002v!\u0003\u0002\u0002\u0002wx\t\u0005\u0002\u0002x#\u0003\u0002\u0002\u0002\n).68?Yko";
   }

   public ATN getATN() {
      return _ATN;
   }

   public SearchQueryParser(TokenStream input) {
      super(input);
      this._interp = new ParserATNSimulator(this, _ATN, _decisionToDFA, _sharedContextCache);
   }

   public final SearchQueryParser.QueryContext query() throws RecognitionException {
      SearchQueryParser.QueryContext _localctx = new SearchQueryParser.QueryContext(this._ctx, this.getState());
      this.enterRule(_localctx, 0, 0);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(34);
         this.expression();
         this.setState(35);
         this.match(-1);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.ExpressionContext expression() throws RecognitionException {
      SearchQueryParser.ExpressionContext _localctx = new SearchQueryParser.ExpressionContext(this._ctx, this.getState());
      this.enterRule(_localctx, 2, 1);

      try {
         this.setState(54);
         this._errHandler.sync(this);
         switch (this._input.LA(1)) {
            case 7:
               this.enterOuterAlt(_localctx, 2);
               this.setState(46);
               this.leftPar();
               this.setState(47);
               this.expression();
               this.setState(48);
               this.rightPar();
               this.setState(52);
               this._errHandler.sync(this);
               int _la = this._input.LA(1);
               if ((_la & -64) == 0 && (1L << _la & 14336L) != 0L) {
                  this.setState(49);
                  this.operator();
                  this.setState(50);
                  this.expression();
               }
               break;
            case 8:
            case 9:
            case 10:
            case 11:
            case 12:
            case 13:
            case 14:
            case 15:
            case 16:
            default:
               throw new NoViableAltException(this);
            case 17:
            case 18:
            case 19:
            case 20:
               this.enterOuterAlt(_localctx, 1);
               this.setState(39);
               this._errHandler.sync(this);
               switch (((ParserATNSimulator)this.getInterpreter()).adaptivePredict(this._input, 0, this._ctx)) {
                  case 1:
                     this.setState(37);
                     this.regCriteria();
                     break;
                  case 2:
                     this.setState(38);
                     this.rangeCriteria();
               }

               this.setState(44);
               this._errHandler.sync(this);
               int _lax = this._input.LA(1);
               if ((_lax & -64) == 0 && (1L << _lax & 14336L) != 0L) {
                  this.setState(41);
                  this.operator();
                  this.setState(42);
                  this.expression();
               }
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.RegCriteriaContext regCriteria() throws RecognitionException {
      SearchQueryParser.RegCriteriaContext _localctx = new SearchQueryParser.RegCriteriaContext(this._ctx, this.getState());
      this.enterRule(_localctx, 4, 2);

      try {
         this.setState(61);
         this._errHandler.sync(this);
         switch (((ParserATNSimulator)this.getInterpreter()).adaptivePredict(this._input, 4, this._ctx)) {
            case 1:
               this.enterOuterAlt(_localctx, 1);
               this.setState(56);
               this.key();
               this.setState(57);
               this.comparator();
               this.setState(58);
               this.value();
               break;
            case 2:
               this.enterOuterAlt(_localctx, 2);
               this.setState(60);
               this.defaultValue();
         }
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.RangeCriteriaContext rangeCriteria() throws RecognitionException {
      SearchQueryParser.RangeCriteriaContext _localctx = new SearchQueryParser.RangeCriteriaContext(this._ctx, this.getState());
      this.enterRule(_localctx, 6, 3);

      try {
         this.setState(87);
         this._errHandler.sync(this);
         switch (((ParserATNSimulator)this.getInterpreter()).adaptivePredict(this._input, 5, this._ctx)) {
            case 1:
               this.enterOuterAlt(_localctx, 1);
               this.setState(63);
               this.rangeKey();
               this.setState(64);
               this.match(5);
               this.setState(65);
               this.match(9);
               this.setState(66);
               this.rangeBound();
               this.setState(67);
               this.match(14);
               this.setState(68);
               this.rangeBound();
               this.setState(69);
               this.match(10);
               break;
            case 2:
               this.enterOuterAlt(_localctx, 2);
               this.setState(71);
               this.rangeKey();
               this.setState(72);
               this.match(15);
               this.setState(73);
               this.match(9);
               this.setState(74);
               this.rangeBound();
               this.setState(75);
               this.match(14);
               this.setState(76);
               this.rangeBound();
               this.setState(77);
               this.match(10);
               break;
            case 3:
               this.enterOuterAlt(_localctx, 3);
               this.setState(79);
               this.rangeKey();
               this.setState(80);
               this.match(16);
               this.setState(81);
               this.match(9);
               this.setState(82);
               this.rangeBound();
               this.setState(83);
               this.match(14);
               this.setState(84);
               this.rangeBound();
               this.setState(85);
               this.match(10);
         }
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.RangeKeyContext rangeKey() throws RecognitionException {
      SearchQueryParser.RangeKeyContext _localctx = new SearchQueryParser.RangeKeyContext(this._ctx, this.getState());
      this.enterRule(_localctx, 8, 4);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(89);
         this.match(18);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.RangeBoundContext rangeBound() throws RecognitionException {
      SearchQueryParser.RangeBoundContext _localctx = new SearchQueryParser.RangeBoundContext(this._ctx, this.getState());
      this.enterRule(_localctx, 10, 5);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(91);
         int _la = this._input.LA(1);
         if ((_la & -64) == 0 && (1L << _la & 1966080L) != 0L) {
            if (this._input.LA(1) == -1) {
               this.matchedEOF = true;
            }

            this._errHandler.reportMatch(this);
            this.consume();
         } else {
            this._errHandler.recoverInline(this);
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.OperatorContext operator() throws RecognitionException {
      SearchQueryParser.OperatorContext _localctx = new SearchQueryParser.OperatorContext(this._ctx, this.getState());
      this.enterRule(_localctx, 12, 6);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(93);
         int _la = this._input.LA(1);
         if ((_la & -64) == 0 && (1L << _la & 14336L) != 0L) {
            if (this._input.LA(1) == -1) {
               this.matchedEOF = true;
            }

            this._errHandler.reportMatch(this);
            this.consume();
         } else {
            this._errHandler.recoverInline(this);
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.LeftParContext leftPar() throws RecognitionException {
      SearchQueryParser.LeftParContext _localctx = new SearchQueryParser.LeftParContext(this._ctx, this.getState());
      this.enterRule(_localctx, 14, 7);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(95);
         this.match(7);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.RightParContext rightPar() throws RecognitionException {
      SearchQueryParser.RightParContext _localctx = new SearchQueryParser.RightParContext(this._ctx, this.getState());
      this.enterRule(_localctx, 16, 8);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(97);
         this.match(8);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.KeyContext key() throws RecognitionException {
      SearchQueryParser.KeyContext _localctx = new SearchQueryParser.KeyContext(this._ctx, this.getState());
      this.enterRule(_localctx, 18, 9);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(99);
         this.match(18);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.ComparatorContext comparator() throws RecognitionException {
      SearchQueryParser.ComparatorContext _localctx = new SearchQueryParser.ComparatorContext(this._ctx, this.getState());
      this.enterRule(_localctx, 20, 10);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(101);
         int _la = this._input.LA(1);
         if ((_la & -64) == 0 && (1L << _la & 98430L) != 0L) {
            if (this._input.LA(1) == -1) {
               this.matchedEOF = true;
            }

            this._errHandler.reportMatch(this);
            this.consume();
         } else {
            this._errHandler.recoverInline(this);
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.ValueContext value() throws RecognitionException {
      SearchQueryParser.ValueContext _localctx = new SearchQueryParser.ValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 22, 11);

      try {
         this.setState(105);
         this._errHandler.sync(this);
         switch (this._input.LA(1)) {
            case 17:
            case 18:
            case 19:
               this.enterOuterAlt(_localctx, 2);
               this.setState(104);
               this.unQuotedValue();
               break;
            case 20:
               this.enterOuterAlt(_localctx, 1);
               this.setState(103);
               this.quotedValue();
               break;
            default:
               throw new NoViableAltException(this);
         }
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.DefaultValueContext defaultValue() throws RecognitionException {
      SearchQueryParser.DefaultValueContext _localctx = new SearchQueryParser.DefaultValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 24, 12);

      try {
         this.setState(109);
         this._errHandler.sync(this);
         switch (this._input.LA(1)) {
            case 17:
            case 18:
            case 19:
               this.enterOuterAlt(_localctx, 2);
               this.setState(108);
               this.defaultUnQuotedValue();
               break;
            case 20:
               this.enterOuterAlt(_localctx, 1);
               this.setState(107);
               this.defaultQuotedValue();
               break;
            default:
               throw new NoViableAltException(this);
         }
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.QuotedValueContext quotedValue() throws RecognitionException {
      SearchQueryParser.QuotedValueContext _localctx = new SearchQueryParser.QuotedValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 26, 13);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(111);
         this.match(20);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.UnQuotedValueContext unQuotedValue() throws RecognitionException {
      SearchQueryParser.UnQuotedValueContext _localctx = new SearchQueryParser.UnQuotedValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 28, 14);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(113);
         int _la = this._input.LA(1);
         if ((_la & -64) == 0 && (1L << _la & 917504L) != 0L) {
            if (this._input.LA(1) == -1) {
               this.matchedEOF = true;
            }

            this._errHandler.reportMatch(this);
            this.consume();
         } else {
            this._errHandler.recoverInline(this);
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.DefaultQuotedValueContext defaultQuotedValue() throws RecognitionException {
      SearchQueryParser.DefaultQuotedValueContext _localctx = new SearchQueryParser.DefaultQuotedValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 30, 15);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(115);
         this.match(20);
      } catch (RecognitionException var6) {
         _localctx.exception = var6;
         this._errHandler.reportError(this, var6);
         this._errHandler.recover(this, var6);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   public final SearchQueryParser.DefaultUnQuotedValueContext defaultUnQuotedValue() throws RecognitionException {
      SearchQueryParser.DefaultUnQuotedValueContext _localctx = new SearchQueryParser.DefaultUnQuotedValueContext(this._ctx, this.getState());
      this.enterRule(_localctx, 32, 16);

      try {
         this.enterOuterAlt(_localctx, 1);
         this.setState(117);
         int _la = this._input.LA(1);
         if ((_la & -64) == 0 && (1L << _la & 917504L) != 0L) {
            if (this._input.LA(1) == -1) {
               this.matchedEOF = true;
            }

            this._errHandler.reportMatch(this);
            this.consume();
         } else {
            this._errHandler.recoverInline(this);
         }
      } catch (RecognitionException var7) {
         _localctx.exception = var7;
         this._errHandler.reportError(this, var7);
         this._errHandler.recover(this, var7);
      } finally {
         this.exitRule();
      }

      return _localctx;
   }

   static {
      RuntimeMetaData.checkVersion("4.7.2", "4.7.1");

      for (int i = 0; i < tokenNames.length; i++) {
         tokenNames[i] = VOCABULARY.getLiteralName(i);
         if (tokenNames[i] == null) {
            tokenNames[i] = VOCABULARY.getSymbolicName(i);
         }

         if (tokenNames[i] == null) {
            tokenNames[i] = "<INVALID>";
         }
      }

      _ATN = new ATNDeserializer()
         .deserialize(
            "\u0003悋Ꜫ脳맭䅼㯧瞆奤\u0003\u0017z\u0004\u0002\t\u0002\u0004\u0003\t\u0003\u0004\u0004\t\u0004\u0004\u0005\t\u0005\u0004\u0006\t\u0006\u0004\u0007\t\u0007\u0004\b\t\b\u0004\t\t\t\u0004\n\t\n\u0004\u000b\t\u000b\u0004\f\t\f\u0004\r\t\r\u0004\u000e\t\u000e\u0004\u000f\t\u000f\u0004\u0010\t\u0010\u0004\u0011\t\u0011\u0004\u0012\t\u0012\u0003\u0002\u0003\u0002\u0003\u0002\u0003\u0003\u0003\u0003\u0005\u0003*\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u0003/\n\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0003\u0005\u00037\n\u0003\u0005\u00039\n\u0003\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0003\u0004\u0005\u0004@\n\u0004\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0003\u0005\u0005\u0005Z\n\u0005\u0003\u0006\u0003\u0006\u0003\u0007\u0003\u0007\u0003\b\u0003\b\u0003\t\u0003\t\u0003\n\u0003\n\u0003\u000b\u0003\u000b\u0003\f\u0003\f\u0003\r\u0003\r\u0005\rl\n\r\u0003\u000e\u0003\u000e\u0005\u000ep\n\u000e\u0003\u000f\u0003\u000f\u0003\u0010\u0003\u0010\u0003\u0011\u0003\u0011\u0003\u0012\u0003\u0012\u0003\u0012\u0002\u0002\u0013\u0002\u0004\u0006\b\n\f\u000e\u0010\u0012\u0014\u0016\u0018\u001a\u001c\u001e \"\u0002\u0006\u0003\u0002\u0013\u0016\u0003\u0002\r\u000f\u0004\u0002\u0003\b\u0011\u0012\u0003\u0002\u0013\u0015\u0002q\u0002$\u0003\u0002\u0002\u0002\u00048\u0003\u0002\u0002\u0002\u0006?\u0003\u0002\u0002\u0002\bY\u0003\u0002\u0002\u0002\n[\u0003\u0002\u0002\u0002\f]\u0003\u0002\u0002\u0002\u000e_\u0003\u0002\u0002\u0002\u0010a\u0003\u0002\u0002\u0002\u0012c\u0003\u0002\u0002\u0002\u0014e\u0003\u0002\u0002\u0002\u0016g\u0003\u0002\u0002\u0002\u0018k\u0003\u0002\u0002\u0002\u001ao\u0003\u0002\u0002\u0002\u001cq\u0003\u0002\u0002\u0002\u001es\u0003\u0002\u0002\u0002 u\u0003\u0002\u0002\u0002\"w\u0003\u0002\u0002\u0002$%\u0005\u0004\u0003\u0002%&\u0007\u0002\u0002\u0003&\u0003\u0003\u0002\u0002\u0002'*\u0005\u0006\u0004\u0002(*\u0005\b\u0005\u0002)'\u0003\u0002\u0002\u0002)(\u0003\u0002\u0002\u0002*.\u0003\u0002\u0002\u0002+,\u0005\u000e\b\u0002,-\u0005\u0004\u0003\u0002-/\u0003\u0002\u0002\u0002.+\u0003\u0002\u0002\u0002./\u0003\u0002\u0002\u0002/9\u0003\u0002\u0002\u000201\u0005\u0010\t\u000212\u0005\u0004\u0003\u000226\u0005\u0012\n\u000234\u0005\u000e\b\u000245\u0005\u0004\u0003\u000257\u0003\u0002\u0002\u000263\u0003\u0002\u0002\u000267\u0003\u0002\u0002\u000279\u0003\u0002\u0002\u00028)\u0003\u0002\u0002\u000280\u0003\u0002\u0002\u00029\u0005\u0003\u0002\u0002\u0002:;\u0005\u0014\u000b\u0002;<\u0005\u0016\f\u0002<=\u0005\u0018\r\u0002=@\u0003\u0002\u0002\u0002>@\u0005\u001a\u000e\u0002?:\u0003\u0002\u0002\u0002?>\u0003\u0002\u0002\u0002@\u0007\u0003\u0002\u0002\u0002AB\u0005\n\u0006\u0002BC\u0007\u0007\u0002\u0002CD\u0007\u000b\u0002\u0002DE\u0005\f\u0007\u0002EF\u0007\u0010\u0002\u0002FG\u0005\f\u0007\u0002GH\u0007\f\u0002\u0002HZ\u0003\u0002\u0002\u0002IJ\u0005\n\u0006\u0002JK\u0007\u0011\u0002\u0002KL\u0007\u000b\u0002\u0002LM\u0005\f\u0007\u0002MN\u0007\u0010\u0002\u0002NO\u0005\f\u0007\u0002OP\u0007\f\u0002\u0002PZ\u0003\u0002\u0002\u0002QR\u0005\n\u0006\u0002RS\u0007\u0012\u0002\u0002ST\u0007\u000b\u0002\u0002TU\u0005\f\u0007\u0002UV\u0007\u0010\u0002\u0002VW\u0005\f\u0007\u0002WX\u0007\f\u0002\u0002XZ\u0003\u0002\u0002\u0002YA\u0003\u0002\u0002\u0002YI\u0003\u0002\u0002\u0002YQ\u0003\u0002\u0002\u0002Z\t\u0003\u0002\u0002\u0002[\\\u0007\u0014\u0002\u0002\\\u000b\u0003\u0002\u0002\u0002]^\t\u0002\u0002\u0002^\r\u0003\u0002\u0002\u0002_`\t\u0003\u0002\u0002`\u000f\u0003\u0002\u0002\u0002ab\u0007\t\u0002\u0002b\u0011\u0003\u0002\u0002\u0002cd\u0007\n\u0002\u0002d\u0013\u0003\u0002\u0002\u0002ef\u0007\u0014\u0002\u0002f\u0015\u0003\u0002\u0002\u0002gh\t\u0004\u0002\u0002h\u0017\u0003\u0002\u0002\u0002il\u0005\u001c\u000f\u0002jl\u0005\u001e\u0010\u0002ki\u0003\u0002\u0002\u0002kj\u0003\u0002\u0002\u0002l\u0019\u0003\u0002\u0002\u0002mp\u0005 \u0011\u0002np\u0005\"\u0012\u0002om\u0003\u0002\u0002\u0002on\u0003\u0002\u0002\u0002p\u001b\u0003\u0002\u0002\u0002qr\u0007\u0016\u0002\u0002r\u001d\u0003\u0002\u0002\u0002st\t\u0005\u0002\u0002t\u001f\u0003\u0002\u0002\u0002uv\u0007\u0016\u0002\u0002v!\u0003\u0002\u0002\u0002wx\t\u0005\u0002\u0002x#\u0003\u0002\u0002\u0002\n).68?Yko"
               .toCharArray()
         );
      _decisionToDFA = new DFA[_ATN.getNumberOfDecisions()];

      for (int i = 0; i < _ATN.getNumberOfDecisions(); i++) {
         _decisionToDFA[i] = new DFA(_ATN.getDecisionState(i), i);
      }
   }

   public static class ComparatorContext extends ParserRuleContext {
      public TerminalNode EQ() {
         return this.getToken(5, 0);
      }

      public TerminalNode NEQ() {
         return this.getToken(6, 0);
      }

      public TerminalNode GT() {
         return this.getToken(1, 0);
      }

      public TerminalNode GTE() {
         return this.getToken(2, 0);
      }

      public TerminalNode LT() {
         return this.getToken(3, 0);
      }

      public TerminalNode LTE() {
         return this.getToken(4, 0);
      }

      public TerminalNode CONTAINS() {
         return this.getToken(15, 0);
      }

      public TerminalNode NOT_CONTAINS() {
         return this.getToken(16, 0);
      }

      public ComparatorContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 10;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterComparator(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitComparator(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitComparator(this) : visitor.visitChildren(this));
      }
   }

   public static class DefaultQuotedValueContext extends ParserRuleContext {
      public TerminalNode DOUBLE_QUOTED_VALUE() {
         return this.getToken(20, 0);
      }

      public DefaultQuotedValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 15;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterDefaultQuotedValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitDefaultQuotedValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitDefaultQuotedValue(this) : visitor.visitChildren(this));
      }
   }

   public static class DefaultUnQuotedValueContext extends ParserRuleContext {
      public TerminalNode NUMS() {
         return this.getToken(17, 0);
      }

      public TerminalNode ALPHANUMERIC() {
         return this.getToken(18, 0);
      }

      public TerminalNode UNQUOTED_VALUE() {
         return this.getToken(19, 0);
      }

      public DefaultUnQuotedValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 16;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterDefaultUnQuotedValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitDefaultUnQuotedValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitDefaultUnQuotedValue(this) : visitor.visitChildren(this));
      }
   }

   public static class DefaultValueContext extends ParserRuleContext {
      public SearchQueryParser.DefaultQuotedValueContext defaultQuotedValue() {
         return (SearchQueryParser.DefaultQuotedValueContext)this.getRuleContext(SearchQueryParser.DefaultQuotedValueContext.class, 0);
      }

      public SearchQueryParser.DefaultUnQuotedValueContext defaultUnQuotedValue() {
         return (SearchQueryParser.DefaultUnQuotedValueContext)this.getRuleContext(SearchQueryParser.DefaultUnQuotedValueContext.class, 0);
      }

      public DefaultValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 12;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterDefaultValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitDefaultValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitDefaultValue(this) : visitor.visitChildren(this));
      }
   }

   public static class ExpressionContext extends ParserRuleContext {
      public SearchQueryParser.RegCriteriaContext regCriteria() {
         return (SearchQueryParser.RegCriteriaContext)this.getRuleContext(SearchQueryParser.RegCriteriaContext.class, 0);
      }

      public SearchQueryParser.RangeCriteriaContext rangeCriteria() {
         return (SearchQueryParser.RangeCriteriaContext)this.getRuleContext(SearchQueryParser.RangeCriteriaContext.class, 0);
      }

      public SearchQueryParser.OperatorContext operator() {
         return (SearchQueryParser.OperatorContext)this.getRuleContext(SearchQueryParser.OperatorContext.class, 0);
      }

      public List<SearchQueryParser.ExpressionContext> expression() {
         return this.getRuleContexts(SearchQueryParser.ExpressionContext.class);
      }

      public SearchQueryParser.ExpressionContext expression(int i) {
         return (SearchQueryParser.ExpressionContext)this.getRuleContext(SearchQueryParser.ExpressionContext.class, i);
      }

      public SearchQueryParser.LeftParContext leftPar() {
         return (SearchQueryParser.LeftParContext)this.getRuleContext(SearchQueryParser.LeftParContext.class, 0);
      }

      public SearchQueryParser.RightParContext rightPar() {
         return (SearchQueryParser.RightParContext)this.getRuleContext(SearchQueryParser.RightParContext.class, 0);
      }

      public ExpressionContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 1;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterExpression(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitExpression(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitExpression(this) : visitor.visitChildren(this));
      }
   }

   public static class KeyContext extends ParserRuleContext {
      public TerminalNode ALPHANUMERIC() {
         return this.getToken(18, 0);
      }

      public KeyContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 9;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterKey(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitKey(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitKey(this) : visitor.visitChildren(this));
      }
   }

   public static class LeftParContext extends ParserRuleContext {
      public TerminalNode LPAR() {
         return this.getToken(7, 0);
      }

      public LeftParContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 7;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterLeftPar(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitLeftPar(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitLeftPar(this) : visitor.visitChildren(this));
      }
   }

   public static class OperatorContext extends ParserRuleContext {
      public TerminalNode AND() {
         return this.getToken(11, 0);
      }

      public TerminalNode OR() {
         return this.getToken(12, 0);
      }

      public TerminalNode NOT() {
         return this.getToken(13, 0);
      }

      public OperatorContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 6;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterOperator(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitOperator(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitOperator(this) : visitor.visitChildren(this));
      }
   }

   public static class QueryContext extends ParserRuleContext {
      public SearchQueryParser.ExpressionContext expression() {
         return (SearchQueryParser.ExpressionContext)this.getRuleContext(SearchQueryParser.ExpressionContext.class, 0);
      }

      public TerminalNode EOF() {
         return this.getToken(-1, 0);
      }

      public QueryContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 0;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterQuery(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitQuery(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitQuery(this) : visitor.visitChildren(this));
      }
   }

   public static class QuotedValueContext extends ParserRuleContext {
      public TerminalNode DOUBLE_QUOTED_VALUE() {
         return this.getToken(20, 0);
      }

      public QuotedValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 13;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterQuotedValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitQuotedValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitQuotedValue(this) : visitor.visitChildren(this));
      }
   }

   public static class RangeBoundContext extends ParserRuleContext {
      public TerminalNode NUMS() {
         return this.getToken(17, 0);
      }

      public TerminalNode ALPHANUMERIC() {
         return this.getToken(18, 0);
      }

      public TerminalNode UNQUOTED_VALUE() {
         return this.getToken(19, 0);
      }

      public TerminalNode DOUBLE_QUOTED_VALUE() {
         return this.getToken(20, 0);
      }

      public RangeBoundContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 5;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterRangeBound(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitRangeBound(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitRangeBound(this) : visitor.visitChildren(this));
      }
   }

   public static class RangeCriteriaContext extends ParserRuleContext {
      public SearchQueryParser.RangeKeyContext rangeKey() {
         return (SearchQueryParser.RangeKeyContext)this.getRuleContext(SearchQueryParser.RangeKeyContext.class, 0);
      }

      public TerminalNode EQ() {
         return this.getToken(5, 0);
      }

      public TerminalNode LSQR() {
         return this.getToken(9, 0);
      }

      public List<SearchQueryParser.RangeBoundContext> rangeBound() {
         return this.getRuleContexts(SearchQueryParser.RangeBoundContext.class);
      }

      public SearchQueryParser.RangeBoundContext rangeBound(int i) {
         return (SearchQueryParser.RangeBoundContext)this.getRuleContext(SearchQueryParser.RangeBoundContext.class, i);
      }

      public TerminalNode TO() {
         return this.getToken(14, 0);
      }

      public TerminalNode RSQR() {
         return this.getToken(10, 0);
      }

      public TerminalNode CONTAINS() {
         return this.getToken(15, 0);
      }

      public TerminalNode NOT_CONTAINS() {
         return this.getToken(16, 0);
      }

      public RangeCriteriaContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 3;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterRangeCriteria(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitRangeCriteria(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitRangeCriteria(this) : visitor.visitChildren(this));
      }
   }

   public static class RangeKeyContext extends ParserRuleContext {
      public TerminalNode ALPHANUMERIC() {
         return this.getToken(18, 0);
      }

      public RangeKeyContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 4;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterRangeKey(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitRangeKey(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitRangeKey(this) : visitor.visitChildren(this));
      }
   }

   public static class RegCriteriaContext extends ParserRuleContext {
      public SearchQueryParser.KeyContext key() {
         return (SearchQueryParser.KeyContext)this.getRuleContext(SearchQueryParser.KeyContext.class, 0);
      }

      public SearchQueryParser.ComparatorContext comparator() {
         return (SearchQueryParser.ComparatorContext)this.getRuleContext(SearchQueryParser.ComparatorContext.class, 0);
      }

      public SearchQueryParser.ValueContext value() {
         return (SearchQueryParser.ValueContext)this.getRuleContext(SearchQueryParser.ValueContext.class, 0);
      }

      public SearchQueryParser.DefaultValueContext defaultValue() {
         return (SearchQueryParser.DefaultValueContext)this.getRuleContext(SearchQueryParser.DefaultValueContext.class, 0);
      }

      public RegCriteriaContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 2;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterRegCriteria(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitRegCriteria(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitRegCriteria(this) : visitor.visitChildren(this));
      }
   }

   public static class RightParContext extends ParserRuleContext {
      public TerminalNode RPAR() {
         return this.getToken(8, 0);
      }

      public RightParContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 8;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterRightPar(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitRightPar(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitRightPar(this) : visitor.visitChildren(this));
      }
   }

   public static class UnQuotedValueContext extends ParserRuleContext {
      public TerminalNode NUMS() {
         return this.getToken(17, 0);
      }

      public TerminalNode ALPHANUMERIC() {
         return this.getToken(18, 0);
      }

      public TerminalNode UNQUOTED_VALUE() {
         return this.getToken(19, 0);
      }

      public UnQuotedValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 14;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterUnQuotedValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitUnQuotedValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitUnQuotedValue(this) : visitor.visitChildren(this));
      }
   }

   public static class ValueContext extends ParserRuleContext {
      public SearchQueryParser.QuotedValueContext quotedValue() {
         return (SearchQueryParser.QuotedValueContext)this.getRuleContext(SearchQueryParser.QuotedValueContext.class, 0);
      }

      public SearchQueryParser.UnQuotedValueContext unQuotedValue() {
         return (SearchQueryParser.UnQuotedValueContext)this.getRuleContext(SearchQueryParser.UnQuotedValueContext.class, 0);
      }

      public ValueContext(ParserRuleContext parent, int invokingState) {
         super(parent, invokingState);
      }

      public int getRuleIndex() {
         return 11;
      }

      public void enterRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).enterValue(this);
         }
      }

      public void exitRule(ParseTreeListener listener) {
         if (listener instanceof SearchQueryListener) {
            ((SearchQueryListener)listener).exitValue(this);
         }
      }

      public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
         return (T)(visitor instanceof SearchQueryVisitor ? ((SearchQueryVisitor)visitor).visitValue(this) : visitor.visitChildren(this));
      }
   }
}
