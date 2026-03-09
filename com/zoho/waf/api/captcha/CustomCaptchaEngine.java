package com.zoho.waf.api.captcha;

import com.jhlabs.image.PinchFilter;
import com.jhlabs.image.SwimFilter;
import com.octo.captcha.CaptchaFactory;
import com.octo.captcha.component.image.backgroundgenerator.BackgroundGenerator;
import com.octo.captcha.component.image.backgroundgenerator.UniColorBackgroundGenerator;
import com.octo.captcha.component.image.color.RandomListColorGenerator;
import com.octo.captcha.component.image.deformation.ImageDeformation;
import com.octo.captcha.component.image.deformation.ImageDeformationByBufferedImageOp;
import com.octo.captcha.component.image.fontgenerator.FontGenerator;
import com.octo.captcha.component.image.fontgenerator.RandomFontGenerator;
import com.octo.captcha.component.image.textpaster.GlyphsPaster;
import com.octo.captcha.component.image.textpaster.TextPaster;
import com.octo.captcha.component.image.textpaster.glyphsvisitor.GlyphsVisitors;
import com.octo.captcha.component.image.textpaster.glyphsvisitor.HorizontalSpaceGlyphsVisitor;
import com.octo.captcha.component.image.textpaster.glyphsvisitor.RotateGlyphsRandomVisitor;
import com.octo.captcha.component.image.textpaster.glyphsvisitor.TranslateAllToRandomPointVisitor;
import com.octo.captcha.component.image.textpaster.glyphsvisitor.TranslateGlyphsVerticalRandomVisitor;
import com.octo.captcha.component.image.wordtoimage.DeformedComposedWordToImage;
import com.octo.captcha.component.image.wordtoimage.WordToImage;
import com.octo.captcha.component.word.FileDictionary;
import com.octo.captcha.component.word.wordgenerator.ComposeDictionaryWordGenerator;
import com.octo.captcha.component.word.wordgenerator.WordGenerator;
import com.octo.captcha.engine.image.ListImageCaptchaEngine;
import com.octo.captcha.image.gimpy.GimpyFactory;
import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

public class CustomCaptchaEngine extends ListImageCaptchaEngine {
   int width;
   int height;
   int wordSpacing;
   int[] font = new int[2];
   private static int[] styles = new int[]{0, 2, 1};

   public CustomCaptchaEngine(int width, int height, int fontSize, int wordSpacing) {
      this.width = width;
      this.height = height;
      this.font[0] = fontSize;
      this.font[1] = fontSize;
      this.wordSpacing = wordSpacing;
      this.buildCustomInitialFactories();
   }

   public CustomCaptchaEngine(int[] imageSize) {
      this(imageSize[0], imageSize[1], imageSize[2], imageSize[3]);
   }

   private List<ImageDeformation> getTextDefinitions() {
      PinchFilter pinch1 = new PinchFilter();
      pinch1.setAmount(-0.6F);
      pinch1.setRadius(70.0F);
      pinch1.setAngle((float) (Math.PI / 16));
      pinch1.setCentreX(0.5F);
      pinch1.setCentreY(1.51F);
      pinch1.setEdgeAction(1);
      PinchFilter pinch2 = new PinchFilter();
      pinch2.setAmount(-0.6F);
      pinch2.setRadius(70.0F);
      pinch2.setAngle((float) (Math.PI / 16));
      pinch2.setCentreX(0.8F);
      pinch2.setCentreY(-0.01F);
      pinch2.setEdgeAction(1);
      SwimFilter swim = new SwimFilter();
      swim.setScale(30.0F);
      swim.setAmount(3.0F);
      swim.setTime(90.0F);
      swim.setEdgeAction(1);
      List<ImageDeformation> textDef = new ArrayList<>();
      textDef.add(new ImageDeformationByBufferedImageOp(pinch1));
      textDef.add(new ImageDeformationByBufferedImageOp(pinch2));
      textDef.add(new ImageDeformationByBufferedImageOp(swim));
      return textDef;
   }

   private FontGenerator getFont(int font) {
      int style = styles[(int)(Math.random() * 3.0)];
      if (font == -1) {
         font = (this.font[0] + this.font[1]) / 2;
      }

      FontGenerator shearedFont = new RandomFontGenerator(
         font,
         font + 5,
         new Font[]{
            new Font("Sans-Serif", style, font), new Font("nyala", style, font), new Font("Bell MT", style, font), new Font("Credit valley", style, font)
         },
         false
      );
      return shearedFont;
   }

   private TextPaster getRandomPaster(int width, int height, int wordSpace) {
      return new GlyphsPaster(
         6,
         10,
         new RandomListColorGenerator(new Color[]{new Color(23, 170, 27), new Color(220, 34, 11), new Color(23, 67, 172)}),
         new GlyphsVisitors[]{
            new TranslateGlyphsVerticalRandomVisitor(2.0),
            new HorizontalSpaceGlyphsVisitor(wordSpace),
            new RotateGlyphsRandomVisitor(0.04908738521234052),
            new TranslateAllToRandomPointVisitor()
         }
      );
   }

   protected void buildInitialFactories() {
      WordGenerator dictionaryWords = new ComposeDictionaryWordGenerator(new FileDictionary("toddlist"));
      BackgroundGenerator back = new UniColorBackgroundGenerator(200, 70, Color.white);
      WordToImage word2image = new DeformedComposedWordToImage(
         this.getFont(40), back, this.getRandomPaster(200, 70, 0), new ArrayList(), new ArrayList(), this.getTextDefinitions()
      );
      this.addFactory(new GimpyFactory(dictionaryWords, word2image, false));
   }

   protected void buildCustomInitialFactories() {
      WordGenerator dictionaryWords = new ComposeDictionaryWordGenerator(new FileDictionary("toddlist"));
      BackgroundGenerator back = new UniColorBackgroundGenerator(this.width, this.height, Color.white);
      WordToImage word2image = new DeformedComposedWordToImage(
         this.getFont(-1), back, this.getRandomPaster(this.width, this.height, this.wordSpacing), new ArrayList(), new ArrayList(), this.getTextDefinitions()
      );
      CaptchaFactory[] capfact = new CaptchaFactory[]{new GimpyFactory(dictionaryWords, word2image, false)};
      this.setFactories(capfact);
   }
}
