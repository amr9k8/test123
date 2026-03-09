package com.adventnet.beans.rangenavigator;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

public class NavigationButtonsPanel extends JPanel implements MouseListener {
   private JButton firstButton;
   private JButton lastButton;
   private JButton nextButton;
   private JButton previousButton;

   public NavigationButtonsPanel() {
      this.initComponents();
      this.init();
   }

   private void init() {
      this.firstButton.addMouseListener(this);
      this.nextButton.addMouseListener(this);
      this.previousButton.addMouseListener(this);
      this.lastButton.addMouseListener(this);
   }

   private void initComponents() {
      this.firstButton = new JButton();
      this.nextButton = new JButton();
      this.previousButton = new JButton();
      this.lastButton = new JButton();
      this.setLayout(new GridBagLayout());
      this.firstButton.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/first.png")));
      this.firstButton.setBorderPainted(false);
      this.firstButton.setDisabledIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/first_dis.png")));
      this.firstButton.setPreferredSize(new Dimension(30, 26));
      this.firstButton.setRolloverIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/first_over.png")));
      GridBagConstraints var1 = new GridBagConstraints();
      var1.anchor = 17;
      var1.insets = new Insets(0, 10, 0, 0);
      this.add(this.firstButton, var1);
      this.nextButton.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/next.png")));
      this.nextButton.setBorderPainted(false);
      this.nextButton.setDisabledIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/next_dis.png")));
      this.nextButton.setPreferredSize(new Dimension(30, 26));
      this.nextButton.setRolloverEnabled(true);
      this.nextButton.setRolloverIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/next_over.png")));
      var1 = new GridBagConstraints();
      var1.gridx = 2;
      var1.gridy = 0;
      var1.anchor = 17;
      this.add(this.nextButton, var1);
      this.previousButton.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/previous.png")));
      this.previousButton.setBorderPainted(false);
      this.previousButton.setDisabledIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/previous_dis.png")));
      this.previousButton.setPreferredSize(new Dimension(30, 26));
      this.previousButton.setRolloverEnabled(true);
      this.previousButton.setRolloverIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/previous_over.png")));
      var1 = new GridBagConstraints();
      var1.gridx = 1;
      var1.gridy = 0;
      var1.anchor = 17;
      this.add(this.previousButton, var1);
      this.lastButton.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/last.png")));
      this.lastButton.setBorderPainted(false);
      this.lastButton.setDisabledIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/last_dis.png")));
      this.lastButton.setPreferredSize(new Dimension(30, 26));
      this.lastButton.setRolloverEnabled(true);
      this.lastButton.setRolloverIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/rangenavigator/last_over.png")));
      var1 = new GridBagConstraints();
      var1.gridx = 3;
      var1.gridy = 0;
      var1.anchor = 17;
      var1.weightx = 0.1;
      var1.insets = new Insets(0, 0, 0, 10);
      this.add(this.lastButton, var1);
   }

   public JButton getFirstButton() {
      return this.firstButton;
   }

   public JButton getPreviousButton() {
      return this.previousButton;
   }

   public JButton getNextButton() {
      return this.nextButton;
   }

   public JButton getLastButton() {
      return this.lastButton;
   }

   public void mouseClicked(MouseEvent var1) {
   }

   public void mouseEntered(MouseEvent var1) {
      JButton var2 = (JButton)var1.getSource();
      var2.setBorderPainted(true);
   }

   public void mouseExited(MouseEvent var1) {
      JButton var2 = (JButton)var1.getSource();
      var2.setBorderPainted(false);
   }

   public void mousePressed(MouseEvent var1) {
   }

   public void mouseReleased(MouseEvent var1) {
   }
}
