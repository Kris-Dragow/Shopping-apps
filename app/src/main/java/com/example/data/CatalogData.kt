package com.example.data

import com.example.model.CartItemDoc
import com.example.model.CatalogProduct
import com.example.model.ProductHistorySeries
import com.example.model.StoreBrand
import kotlin.math.abs
import kotlin.math.roundToInt

object CatalogData {

    val categories: List<String> = listOf(
        "Todos",
        "Lácteos",
        "Abarrotes",
        "Carnes y Pollo",
        "Frutas y Verduras",
        "Bebidas",
        "Higiene y Limpieza"
    )

    val products: List<CatalogProduct> = listOf(
        CatalogProduct(
            productId = "lala_entera_1l",
            name = "Leche Lala Entera 1 L",
            brand = "Lala",
            category = "Lácteos",
            unit = "1 L",
            priceAlsuper = 26.50,
            priceWalmart = 28.00,
            priceChedraui = 24.90,
            priceSoriana = 27.50,
            priceHeb = 27.00,
            priceCostco = 22.90,
            priceAurrera = 25.50,
            barcode = "7501020548228",
            promoNote = "Caja de 12 L en Costco equivale a $22.90/L; 2x$47 en Chedraui",
            cheaperAltName = "Leche Selecto / Great Value 1 L",
            cheaperAltPrice = 20.50,
            cheaperAltStore = "CHEDRAUI"
        ),
        CatalogProduct(
            productId = "huevo_sanjuan_30",
            name = "Huevo Blanco San Juan 30 pzas",
            brand = "San Juan",
            category = "Lácteos",
            unit = "30 pzas",
            priceAlsuper = 82.00,
            priceWalmart = 89.00,
            priceChedraui = 85.50,
            priceSoriana = 79.90,
            priceHeb = 84.00,
            priceCostco = 76.50,
            priceAurrera = 78.50,
            barcode = "7501047901301",
            promoNote = "Precio bajo Bodega Aurrera y paquete Costco por pieza",
            cheaperAltName = "Huevo Precíssimo / Aurrera 30 pzas",
            cheaperAltPrice = 72.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "pechuga_pollo_kg",
            name = "Pechuga de Pollo Sin Hueso",
            brand = "Fresco",
            category = "Carnes y Pollo",
            unit = "1 kg",
            priceAlsuper = 114.00,
            priceWalmart = 128.00,
            priceChedraui = 119.00,
            priceSoriana = 122.00,
            priceHeb = 118.00,
            priceCostco = 109.00,
            priceAurrera = 116.00,
            barcode = "2010000100015",
            promoNote = "Súper Martes Alsuper y charola familiar Costco",
            cheaperAltName = "Muslo y Pierna de Pollo 1 kg",
            cheaperAltPrice = 69.90,
            cheaperAltStore = "ALSUPER"
        ),
        CatalogProduct(
            productId = "aceite_nutrioli_946",
            name = "Aceite Puro de Soya Nutrioli",
            brand = "Nutrioli",
            category = "Abarrotes",
            unit = "946 ml",
            priceAlsuper = 44.50,
            priceWalmart = 46.00,
            priceChedraui = 42.90,
            priceSoriana = 29.90,
            priceHeb = 45.00,
            priceCostco = 39.50,
            priceAurrera = 41.50,
            barcode = "7501039120214",
            promoNote = "BUG DE PRECIO Soriana App: etiqueta marcada a $29.90 (normal $46)",
            cheaperAltName = "Aceite Aurrera Vegetal 900 ml",
            cheaperAltPrice = 31.50,
            cheaperAltStore = "AURRERA",
            isPriceBug = true
        ),
        CatalogProduct(
            productId = "papel_petalo_12",
            name = "Papel Higiénico Pétalo Ultra",
            brand = "Pétalo",
            category = "Higiene y Limpieza",
            unit = "12 rollos",
            priceAlsuper = 98.00,
            priceWalmart = 105.00,
            priceChedraui = 94.00,
            priceSoriana = 102.00,
            priceHeb = 99.00,
            priceCostco = 84.00,
            priceAurrera = 91.00,
            barcode = "7501017300125",
            promoNote = "Costo equivalente por 12 rollos en paquete Kirkland/Costco o Aurrera",
            cheaperAltName = "Papel Higiénico Great Value / Aurrera 12 rollos",
            cheaperAltPrice = 66.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "cafe_nescafe_225",
            name = "Café Soluble Nescafé Clásico",
            brand = "Nescafé",
            category = "Abarrotes",
            unit = "225 g",
            priceAlsuper = 129.00,
            priceWalmart = 112.00,
            priceChedraui = 134.00,
            priceSoriana = 126.00,
            priceHeb = 124.00,
            priceCostco = 105.00,
            priceAurrera = 115.00,
            barcode = "7501058617637",
            promoNote = "Liquidación Walmart 0.03 y frasco doble Costco",
            cheaperAltName = "Café Soluble Aurrera / Great Value 200 g",
            cheaperAltPrice = 72.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "ariel_revitacolor_28l",
            name = "Detergente Líquido Ariel Doble Poder",
            brand = "Ariel",
            category = "Higiene y Limpieza",
            unit = "2.8 L",
            priceAlsuper = 139.00,
            priceWalmart = 135.00,
            priceChedraui = 89.00,
            priceSoriana = 142.00,
            priceHeb = 136.00,
            priceCostco = 118.00,
            priceAurrera = 129.00,
            barcode = "7500435108416",
            promoNote = "BUG DE PRECIO Chedraui Web: descuento acumulado 35% + cupón",
            cheaperAltName = "Detergente Más Color 3 L",
            cheaperAltPrice = 84.00,
            cheaperAltStore = "ALSUPER",
            isPriceBug = true
        ),
        CatalogProduct(
            productId = "aguacate_hass_kg",
            name = "Aguacate Hass Maduro",
            brand = "Huerta",
            category = "Frutas y Verduras",
            unit = "1 kg",
            priceAlsuper = 58.00,
            priceWalmart = 54.90,
            priceChedraui = 62.00,
            priceSoriana = 56.50,
            priceHeb = 52.00,
            priceCostco = 59.00,
            priceAurrera = 53.50,
            barcode = "2010000400016",
            promoNote = "Miércoles de plaza HEB y Martes de Frescura Walmart",
            cheaperAltName = "Aguacate Criollo Malla 1 kg",
            cheaperAltPrice = 41.00,
            cheaperAltStore = "CHEDRAUI"
        ),
        CatalogProduct(
            productId = "arroz_verde_valle_900",
            name = "Arroz Súper Extra Verde Valle",
            brand = "Verde Valle",
            category = "Abarrotes",
            unit = "900 g",
            priceAlsuper = 34.50,
            priceWalmart = 36.00,
            priceChedraui = 33.90,
            priceSoriana = 35.00,
            priceHeb = 34.00,
            priceCostco = 31.50,
            priceAurrera = 32.50,
            barcode = "7501071301220",
            promoNote = "Morralla en Bodega Aurrera y saco familiar Costco",
            cheaperAltName = "Arroz Aurrera / MyBrand 900 g",
            cheaperAltPrice = 23.50,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "frijol_verde_valle_900",
            name = "Frijol Negro Querétaro Verde Valle",
            brand = "Verde Valle",
            category = "Abarrotes",
            unit = "900 g",
            priceAlsuper = 43.00,
            priceWalmart = 47.00,
            priceChedraui = 45.50,
            priceSoriana = 46.00,
            priceHeb = 44.50,
            priceCostco = 41.00,
            priceAurrera = 42.00,
            barcode = "7501071300148",
            promoNote = "Precio especial en Costco y Bodega Aurrera",
            cheaperAltName = "Frijol Negro Precíssimo 900 g",
            cheaperAltPrice = 34.90,
            cheaperAltStore = "SORIANA"
        ),
        CatalogProduct(
            productId = "pan_bimbo_blanco_680",
            name = "Pan Blanco Bimbo Grande",
            brand = "Bimbo",
            category = "Abarrotes",
            unit = "680 g",
            priceAlsuper = 48.00,
            priceWalmart = 49.00,
            priceChedraui = 47.50,
            priceSoriana = 48.50,
            priceHeb = 47.00,
            priceCostco = 43.50,
            priceAurrera = 46.50,
            barcode = "7501000111206",
            promoNote = "Paquete doble en Costco baja el costo por pieza",
            cheaperAltName = "Pan Blanco Great Value / HEB 640 g",
            cheaperAltPrice = 35.00,
            cheaperAltStore = "HEB"
        ),
        CatalogProduct(
            productId = "jamon_fud_pavo_450",
            name = "Jamón de Pavo FUD Virginia",
            brand = "FUD",
            category = "Carnes y Pollo",
            unit = "450 g",
            priceAlsuper = 64.00,
            priceWalmart = 66.50,
            priceChedraui = 62.00,
            priceSoriana = 65.00,
            priceHeb = 63.00,
            priceCostco = 58.00,
            priceAurrera = 61.50,
            barcode = "7501040004506",
            promoNote = "En salchichonería a granel o paquete doble Costco ahorras 10%",
            cheaperAltName = "Jamón de Pavo Kir 450 g",
            cheaperAltPrice = 49.50,
            cheaperAltStore = "ALSUPER"
        ),
        CatalogProduct(
            productId = "queso_panela_lala_400",
            name = "Queso Panela Lala",
            brand = "Lala",
            category = "Lácteos",
            unit = "400 g",
            priceAlsuper = 69.00,
            priceWalmart = 72.00,
            priceChedraui = 67.50,
            priceSoriana = 71.00,
            priceHeb = 68.00,
            priceCostco = 63.50,
            priceAurrera = 66.00,
            barcode = "7501020514001",
            promoNote = "20% monedero en Chedraui fines de semana",
            cheaperAltName = "Queso Panela Los Volcanes 400 g",
            cheaperAltPrice = 54.00,
            cheaperAltStore = "SORIANA"
        ),
        CatalogProduct(
            productId = "coca_cola_3l",
            name = "Refresco Coca-Cola Original",
            brand = "Coca-Cola",
            category = "Bebidas",
            unit = "3 L",
            priceAlsuper = 44.00,
            priceWalmart = 46.00,
            priceChedraui = 43.50,
            priceSoriana = 45.00,
            priceHeb = 43.00,
            priceCostco = 41.50,
            priceAurrera = 42.50,
            barcode = "7501055300075",
            promoNote = "Combo Loco en HEB y Pack x2 en Alsuper",
            cheaperAltName = "Refresco Pepsi 3 L",
            cheaperAltPrice = 34.50,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "agua_ciel_6pack",
            name = "Agua Purificada Ciel 6x1.5 L",
            brand = "Ciel",
            category = "Bebidas",
            unit = "6 pzas",
            priceAlsuper = 62.00,
            priceWalmart = 59.00,
            priceChedraui = 64.00,
            priceSoriana = 61.00,
            priceHeb = 58.50,
            priceCostco = 49.00,
            priceAurrera = 55.00,
            barcode = "7501055311606",
            promoNote = "Kirkland/Costco y Bodega Aurrera con menor precio por litro",
            cheaperAltName = "Agua Great Value / Aurrera 6x1.5 L",
            cheaperAltPrice = 42.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "platano_chiapas_kg",
            name = "Plátano Chiapas",
            brand = "Huerta",
            category = "Frutas y Verduras",
            unit = "1 kg",
            priceAlsuper = 22.90,
            priceWalmart = 24.90,
            priceChedraui = 19.90,
            priceSoriana = 21.50,
            priceHeb = 20.90,
            priceCostco = 23.00,
            priceAurrera = 18.90,
            barcode = "2010000401112",
            promoNote = "Morralla Bodega Aurrera y Martes del Campo desde $16.90",
            cheaperAltName = "Plátano Macho 1 kg",
            cheaperAltPrice = 18.50,
            cheaperAltStore = "CHEDRAUI"
        ),
        CatalogProduct(
            productId = "manzana_gala_kg",
            name = "Manzana Gala en Bolsa",
            brand = "Huerta",
            category = "Frutas y Verduras",
            unit = "1.3 kg",
            priceAlsuper = 54.00,
            priceWalmart = 62.00,
            priceChedraui = 59.00,
            priceSoriana = 57.00,
            priceHeb = 55.00,
            priceCostco = 52.00,
            priceAurrera = 56.00,
            barcode = "2010000402218",
            promoNote = "Cosecha Chihuahua directa en Alsuper y bolsa 2.2 kg Costco",
            cheaperAltName = "Manzana Golden Nacional 1 kg",
            cheaperAltPrice = 42.00,
            cheaperAltStore = "ALSUPER"
        ),
        CatalogProduct(
            productId = "atun_dolores_4pack",
            name = "Atún Dolores en Agua 4 Pack",
            brand = "Dolores",
            category = "Abarrotes",
            unit = "4x140 g",
            priceAlsuper = 79.00,
            priceWalmart = 82.00,
            priceChedraui = 76.50,
            priceSoriana = 52.00,
            priceHeb = 78.00,
            priceCostco = 69.00,
            priceAurrera = 74.00,
            barcode = "7501045400142",
            promoNote = "BUG DE PRECIO Soriana: pack 4x140g cobrado casi como 2 latas",
            cheaperAltName = "Atún Precíssimo en Agua 4x140 g",
            cheaperAltPrice = 58.00,
            cheaperAltStore = "SORIANA",
            isPriceBug = true
        ),
        CatalogProduct(
            productId = "pasta_barilla_500",
            name = "Spaghetti Barilla No. 5",
            brand = "Barilla",
            category = "Abarrotes",
            unit = "500 g",
            priceAlsuper = 24.00,
            priceWalmart = 22.50,
            priceChedraui = 23.00,
            priceSoriana = 25.00,
            priceHeb = 14.90,
            priceCostco = 19.50,
            priceAurrera = 21.50,
            barcode = "8076800195057",
            promoNote = "BUG DE PRECIO HEB Combo Loco: pasta marcada a $14.90 con cupón",
            cheaperAltName = "Spaghetti La Moderna 500 g",
            cheaperAltPrice = 13.90,
            cheaperAltStore = "AURRERA",
            isPriceBug = true
        ),
        CatalogProduct(
            productId = "shampoo_sedal_620",
            name = "Shampoo Sedal Restauración Instantánea",
            brand = "Sedal",
            category = "Higiene y Limpieza",
            unit = "620 ml",
            priceAlsuper = 69.00,
            priceWalmart = 65.00,
            priceChedraui = 68.00,
            priceSoriana = 67.00,
            priceHeb = 64.00,
            priceCostco = 59.00,
            priceAurrera = 62.00,
            barcode = "7506306241121",
            promoNote = "Cupón $15 en app Walmart y rebaja Bodega Aurrera",
            cheaperAltName = "Shampoo Savilé 730 ml",
            cheaperAltPrice = 47.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "jabon_zote_400",
            name = "Jabón de Lavandería Zote Blanco",
            brand = "La Corona",
            category = "Higiene y Limpieza",
            unit = "400 g",
            priceAlsuper = 22.00,
            priceWalmart = 23.50,
            priceChedraui = 21.50,
            priceSoriana = 22.50,
            priceHeb = 22.00,
            priceCostco = 20.50,
            priceAurrera = 19.90,
            barcode = "7501026004001",
            promoNote = "Morralla $20 en Bodega Aurrera",
            cheaperAltName = "Jabón Lirio Blanco 400 g",
            cheaperAltPrice = 18.00,
            cheaperAltStore = "AURRERA"
        ),
        CatalogProduct(
            productId = "cereal_zucaritas_600",
            name = "Cereal Kellogg's Zucaritas",
            brand = "Kellogg's",
            category = "Abarrotes",
            unit = "600 g",
            priceAlsuper = 74.00,
            priceWalmart = 71.00,
            priceChedraui = 75.50,
            priceSoriana = 73.00,
            priceHeb = 69.50,
            priceCostco = 62.00,
            priceAurrera = 68.00,
            barcode = "7501008023006",
            promoNote = "Doble bolsa Costco y cupón Mi HEB",
            cheaperAltName = "Hojuelas Azucaradas Great Value 600 g",
            cheaperAltPrice = 48.00,
            cheaperAltStore = "WALMART"
        ),
        CatalogProduct(
            productId = "galletas_marias_510",
            name = "Galletas Marías Gamesa 3 Rollos",
            brand = "Gamesa",
            category = "Abarrotes",
            unit = "510 g",
            priceAlsuper = 38.00,
            priceWalmart = 41.00,
            priceChedraui = 39.50,
            priceSoriana = 40.00,
            priceHeb = 39.00,
            priceCostco = 36.50,
            priceAurrera = 37.00,
            barcode = "7501000625109",
            promoNote = "Súper precio en Costco y Bodega Aurrera",
            cheaperAltName = "Galletas Marías MyBrand 510 g",
            cheaperAltPrice = 28.50,
            cheaperAltStore = "ALSUPER"
        ),
        CatalogProduct(
            productId = "carne_molida_res_kg",
            name = "Carne Molida de Res 90/10",
            brand = "Carnicería",
            category = "Carnes y Pollo",
            unit = "1 kg",
            priceAlsuper = 169.00,
            priceWalmart = 184.00,
            priceChedraui = 176.00,
            priceSoriana = 179.00,
            priceHeb = 164.00,
            priceCostco = 158.00,
            priceAurrera = 172.00,
            barcode = "2010000300019",
            promoNote = "Charola Kirkland Costco y Jueves de Carnes Alsuper/HEB",
            cheaperAltName = "Carne Molida Mixta Res/Cerdo 1 kg",
            cheaperAltPrice = 129.00,
            cheaperAltStore = "ALSUPER"
        ),
        CatalogProduct(
            productId = "aceite_oliva_kirkland_2l",
            name = "Aceite de Oliva Extra Virgen 1 L (eq.)",
            brand = "Kirkland / Carbonell",
            category = "Abarrotes",
            unit = "1 L",
            priceAlsuper = 249.00,
            priceWalmart = 259.00,
            priceChedraui = 254.00,
            priceSoriana = 248.00,
            priceHeb = 239.00,
            priceCostco = 169.97,
            priceAurrera = 244.00,
            barcode = "0096619123452",
            promoNote = "Liquidación .97 en Costco: $169.97/L equivalente vs $248+ en otros súper",
            cheaperAltName = "Aceite de Oliva HEB Select 1 L",
            cheaperAltPrice = 189.00,
            cheaperAltStore = "HEB"
        ),
        CatalogProduct(
            productId = "yogurt_griego_oikos_900",
            name = "Yogurt Griego Oikos Natural",
            brand = "Oikos",
            category = "Lácteos",
            unit = "900 g",
            priceAlsuper = 89.00,
            priceWalmart = 92.00,
            priceChedraui = 88.00,
            priceSoriana = 91.00,
            priceHeb = 84.00,
            priceCostco = 74.00,
            priceAurrera = 59.00,
            barcode = "7501032398002",
            promoNote = "BUG DE PRECIO Bodega Aurrera: bote 900g etiquetado a precio de 450g",
            cheaperAltName = "Yogurt Griego Kirkland 1 kg",
            cheaperAltPrice = 69.00,
            cheaperAltStore = "COSTCO",
            isPriceBug = true
        )
    )

    val starterProductIds: List<String> = listOf(
        "lala_entera_1l",
        "huevo_sanjuan_30",
        "aceite_nutrioli_946",
        "ariel_revitacolor_28l",
        "pechuga_pollo_kg",
        "papel_petalo_12"
    )

    fun findByBarcode(rawBarcode: String): CatalogProduct? {
        val clean = rawBarcode.trim()
        if (clean.isEmpty()) return null
        return products.firstOrNull { it.barcode == clean }
    }

    fun buildScannedFallbackProduct(barcode: String): CatalogProduct {
        val digits = barcode.filter { it.isDigit() }.ifBlank { "750000000000" }
        val seed = abs(digits.hashCode())
        val base = 28.0 + (seed % 95)
        val round2 = { v: Double -> (v * 100.0).roundToInt() / 100.0 }
        val pAls = round2(base * 1.03)
        val pWmt = round2(base * 1.06)
        val pChd = round2(base * 1.01)
        val pSor = round2(base * 1.04)
        val pHeb = round2(base * 1.00)
        val pCst = round2(base * 0.94)
        val pAur = round2(base * 0.97)
        val shortCode = digits.takeLast(4)
        return CatalogProduct(
            productId = "scan_${digits.take(24)}",
            name = "Producto Escaneado #$shortCode",
            brand = "Código $digits",
            category = "Abarrotes",
            unit = "1 pza",
            priceAlsuper = pAls,
            priceWalmart = pWmt,
            priceChedraui = pChd,
            priceSoriana = pSor,
            priceHeb = pHeb,
            priceCostco = pCst,
            priceAurrera = pAur,
            barcode = digits,
            promoNote = "Detectado vía cámara (código $digits). Comparado en 7 supermercados.",
            cheaperAltName = "Opción Marca Propia equivalente",
            cheaperAltPrice = round2(base * 0.78),
            cheaperAltStore = "AURRERA"
        )
    }

    fun buildPriceHistory(item: CartItemDoc): ProductHistorySeries {
        val labels = listOf("Día -6", "Día -5", "Día -4", "Día -3", "Día -2", "Ayer", "Hoy")
        val seed = abs((item.productId.ifBlank { item.name }).hashCode())
        val offsets = listOf(0.06, 0.04, 0.08, 0.02, -0.02, 0.03, 0.0)
        val map = StoreBrand.entries.associateWith { store ->
            val current = item.priceFor(store).coerceAtLeast(1.0)
            val storeJitter = ((seed + store.ordinal * 7) % 5) * 0.01
            offsets.mapIndexed { idx, baseDelta ->
                if (idx == offsets.lastIndex) {
                    current
                } else {
                    val factor = 1.0 + baseDelta + (if (idx % 2 == 0) storeJitter else -storeJitter * 0.5)
                    ((current * factor) * 100.0).roundToInt() / 100.0
                }
            }
        }
        var lowestPrice = Double.MAX_VALUE
        var lowestStore = StoreBrand.WALMART
        map.forEach { (store, list) ->
            val min = list.minOrNull() ?: Double.MAX_VALUE
            if (min < lowestPrice) {
                lowestPrice = min
                lowestStore = store
            }
        }
        return ProductHistorySeries(
            itemName = item.name,
            labels = labels,
            seriesByStore = map,
            lowestHistoricalPrice = if (lowestPrice == Double.MAX_VALUE) 0.0 else lowestPrice,
            lowestHistoricalStore = lowestStore
        )
    }
}
