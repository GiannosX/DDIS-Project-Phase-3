package gr.tuc.tuclines.model.finance;

/** Τύπος έκπτωσης προωθητικού κωδικού (ποσοστιαία ή σταθερό ποσό). */
public enum PromoType {
    PERCENTAGE,   // value = ποσοστό 0-100
    FIXED_AMOUNT  // value = ποσό σε EUR
}
