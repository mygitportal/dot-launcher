package id.dot.launcher;

import java.math.*;
import java.text.*;
import java.util.Locale;

/** Offline arithmetic for the search field, using Indonesian number writing (25.000 and 2,5). */
final class Calculator {
    private static final MathContext PRECISION=new MathContext(15,RoundingMode.HALF_EVEN);
    private final String text;private int at,depth,operators;
    private Calculator(String text){this.text=text;}
    /** The formatted result, or null when the input is not a complete calculation. */
    static String evaluate(String input){
        if(input==null||input.length()>80)return null;
        String s=input.replace(" ","").replace('x','*').replace('X','*').replace('×','*').replace('÷','/').replace(':','/');
        if(s.endsWith("="))s=s.substring(0,s.length()-1);
        if(s.isEmpty())return null;
        try{
            Calculator c=new Calculator(s);BigDecimal value=c.sum();
            if(c.at!=s.length()||c.operators==0||value.abs().compareTo(new BigDecimal("1E15"))>=0)return null;
            DecimalFormat format=new DecimalFormat("#,##0.########",DecimalFormatSymbols.getInstance(new Locale("id","ID")));
            return format.format(value);
        }catch(RuntimeException invalid){return null;}
    }
    private boolean take(char c){if(at<text.length()&&text.charAt(at)==c){at++;return true;}return false;}
    private BigDecimal sum(){
        BigDecimal value=product();
        while(true){
            if(take('+')){operators++;value=value.add(product(),PRECISION);}
            else if(take('-')){operators++;value=value.subtract(product(),PRECISION);}
            else return value;
        }
    }
    private BigDecimal product(){
        BigDecimal value=factor();
        while(true){
            if(take('*')){operators++;value=value.multiply(factor(),PRECISION);}
            else if(take('/')){operators++;value=value.divide(factor(),PRECISION);}
            else return value;
        }
    }
    private BigDecimal factor(){
        if(++depth>20)throw new IllegalStateException("too deep");
        BigDecimal value;
        if(take('-'))value=factor().negate();
        else if(take('(')){value=sum();if(!take(')'))throw new IllegalStateException("unclosed");}
        else value=number();
        while(take('%')){operators++;value=value.divide(BigDecimal.valueOf(100),PRECISION);}
        depth--;return value;
    }
    private BigDecimal number(){
        int start=at;
        while(at<text.length()&&(Character.isDigit(text.charAt(at))||text.charAt(at)=='.'||text.charAt(at)==','))at++;
        String n=text.substring(start,at);
        // A dot before groups of exactly three digits is a thousands separator; otherwise a decimal point.
        if(n.matches("[1-9]\\d{0,2}(\\.\\d{3})+(,\\d+)?"))n=n.replace(".","");
        return new BigDecimal(n.replace(',','.'));
    }
}
