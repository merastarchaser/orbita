package app.orbita.core;
import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;

public class BudgetMathTest {
    @Test public void exactThresholds(){
        BigDecimal limit=new BigDecimal("100");
        assertEquals("none",BudgetEngine.severity(new BigDecimal("100"),limit));
        assertEquals("yellow",BudgetEngine.severity(new BigDecimal("100.01"),limit));
        assertEquals("yellow",BudgetEngine.severity(new BigDecimal("119.9999"),limit));
        assertEquals("red",BudgetEngine.severity(new BigDecimal("120"),limit));
        assertEquals("red",BudgetEngine.severity(new BigDecimal("500"),limit));
    }
    @Test public void missingOrDisabledLimitDoesNotWarn(){
        assertEquals("none",BudgetEngine.severity(new BigDecimal("300"),null));
        assertEquals("none",BudgetEngine.severity(new BigDecimal("300"),BigDecimal.ZERO));
    }
    @Test public void tinyAndLargeAmountsDoNotLosePrecision(){
        assertEquals("yellow",BudgetEngine.severity(new BigDecimal("0.011999999"),new BigDecimal("0.01")));
        assertEquals("red",BudgetEngine.severity(new BigDecimal("0.012"),new BigDecimal("0.01")));
        assertEquals("red",BudgetEngine.severity(new BigDecimal("999999999999999.99"),new BigDecimal("0.01")));
    }
}
