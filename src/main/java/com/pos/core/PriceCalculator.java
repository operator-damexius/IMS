package com.pos.core;
public class PriceCalculator {
    public static double markupPrice(double cost, double markupPct){ return cost*(1+markupPct/100); }
    public static double marginPrice(double cost, double marginPct){ if(marginPct>=100) throw new IllegalArgumentException("margin <100"); return cost/(1-marginPct/100); }
    public static double marginPct(double cost, double price){ if(price==0) return 0; return (price-cost)/price*100; }
    public static double markupPct(double cost, double price){ if(cost==0) return 0; return (price-cost)/cost*100; }
    public static double vatInclusive(double price, double vatPct){ return price*(1+vatPct/100); }
    public static double vatExtract(double inclusive, double vatPct){ return inclusive/(1+vatPct/100); }
}
