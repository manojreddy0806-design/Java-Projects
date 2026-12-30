package com.manoj.catalog.web;

import com.manoj.catalog.products.Catalog;
import com.manoj.catalog.products.Category;
import com.manoj.catalog.products.Search;
import com.manoj.catalog.products.Sort;
import java.math.BigDecimal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The catalog as web pages for shoppers. Each method fills the model and names the template to show. */
@Controller
class ProductPages {
    private final Catalog catalog;

    ProductPages(Catalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/")
    String home() {
        return "redirect:/products";
    }

    @GetMapping("/products")
    String list(@RequestParam(required = false) String q,
                @RequestParam(required = false) Category category,
                @RequestParam(required = false) BigDecimal max,
                @RequestParam(defaultValue = "name") Sort sort,
                Model model) {
        Search search = new Search(q, category, max, sort);
        model.addAttribute("search", search);
        model.addAttribute("offers", catalog.search(search));
        model.addAttribute("categories", Category.values());
        model.addAttribute("sorts", Sort.values());
        return "list";
    }

    @GetMapping("/products/{sku}")
    String product(@PathVariable String sku, Model model) {
        model.addAttribute("offer", catalog.find(sku));
        return "product";
    }
}
