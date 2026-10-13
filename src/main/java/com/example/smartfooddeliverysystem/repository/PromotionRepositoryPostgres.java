package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public final class PromotionRepositoryPostgres implements PromotionRepository {
    private final DataSource source;
    public PromotionRepositoryPostgres(){source=null;}
    public PromotionRepositoryPostgres(DataSource source){this.source=Objects.requireNonNull(source);}
    private DataSource source(){return source==null?DatabaseConnectionManager.getDataSource():source;}
    public List<Promotion> findByRestaurant(Long id) {
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT * FROM promotions WHERE restaurant_id=? ORDER BY id DESC")) {
            s.setLong(1,id);try(ResultSet r=s.executeQuery()){List<Promotion> list=new ArrayList<>();while(r.next())list.add(map(r));return list;}
        }catch(SQLException e){throw failure(e);}
    }
    public Optional<Promotion> findByCode(String code) {
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT * FROM promotions WHERE code=?")) {
            s.setString(1,Promotion.normalize(code));try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(map(r)):Optional.empty();}
        }catch(SQLException e){throw failure(e);}
    }
    public Promotion save(Promotion p,Long managerId) {
        String sql=p.id()==null
            ?"INSERT INTO promotions(restaurant_id,code,percentage,minimum_subtotal,maximum_discount,expires_on,active) SELECT ?,?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM restaurants WHERE id=? AND manager_id=?) RETURNING *"
            :"UPDATE promotions SET restaurant_id=?,code=?,percentage=?,minimum_subtotal=?,maximum_discount=?,expires_on=?,active=?,version=version+1 WHERE restaurant_id=? AND EXISTS(SELECT 1 FROM restaurants WHERE id=promotions.restaurant_id AND manager_id=?) AND id=? AND version=? RETURNING *";
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement(sql)) {
            s.setLong(1,p.restaurantId());s.setString(2,p.code());s.setBigDecimal(3,p.percentage());s.setBigDecimal(4,p.minimumSubtotal());
            if(p.maximumDiscount()==null)s.setNull(5,Types.NUMERIC);else s.setBigDecimal(5,p.maximumDiscount());
            s.setObject(6,p.expiresOn());s.setBoolean(7,p.active());s.setLong(8,p.restaurantId());s.setLong(9,managerId);
            if(p.id()!=null){s.setLong(10,p.id());s.setLong(11,p.version());}
            try(ResultSet r=s.executeQuery()) {
                if(!r.next())throw new IllegalStateException("Promotion or restaurant ownership changed. Refresh and retry.");
                return map(r);
            }
        }catch(SQLException e){throw failure(e);}
    }
    private RuntimeException failure(SQLException e) {
        if("23505".equals(e.getSQLState()))return new IllegalArgumentException("That promo code already exists. Choose another.");
        return new RuntimeException("Unable to access promotions. Check migration 006.",e);
    }
    private Promotion map(ResultSet r)throws SQLException {
        return new Promotion(r.getLong("id"),r.getLong("restaurant_id"),r.getString("code"),r.getBigDecimal("percentage"),
                r.getBigDecimal("minimum_subtotal"),r.getBigDecimal("maximum_discount"),r.getObject("expires_on",LocalDate.class),
                r.getBoolean("active"),r.getLong("version"));
    }
}
