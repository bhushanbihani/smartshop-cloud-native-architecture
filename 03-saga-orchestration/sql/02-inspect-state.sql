-- Run as local admin after V3 schema migration / startup.
SELECT sku,name,price,stock FROM smartshop_inventory_db.products;
SELECT order_id,sku,quantity,unit_price,released,released_at FROM smartshop_inventory_db.reservations;
SELECT id,customer,sku,quantity,total,status,detail FROM smartshop_order_db.orders;
SELECT id,order_id,amount,status FROM smartshop_payment_db.payments;
