import pathlib, re, sqlite3, tempfile
src = pathlib.Path('../Android/app/src/main/java/in/techgium/drive/CloudStore.java').read_text()
def query(prefix):
    return re.search('"(' + prefix + '[^"]*)"', src).group(1)
with tempfile.TemporaryDirectory() as d:
    dbpath = pathlib.Path(d) / 'queue.sqlite'
    c = sqlite3.connect(dbpath)
    c.execute(query('create table waiting'))
    c.execute(query('create index destination'))
    for i in range(140):
        c.execute(query('insert into waiting'), ('', 'row-%03d' % i))
    c.execute(query('insert into waiting'), ('other', 'private'))
    c.execute(query('update waiting'), ('phone',))
    def next_batch():
        return c.execute(query(r'select seq,payload from waiting where binding=\? order'),('phone',)).fetchall()
    a=next_batch()
    assert len(a)==100
    c.commit()
    c.close()
    c=sqlite3.connect(dbpath)
    assert a==next_batch()
    c.execute(query('insert into waiting'), ('phone','new'))
    where=query('binding=\\? and seq<=')
    c.execute('delete from waiting where '+where, ('phone',a[-1][0]))
    assert len(next_batch())==41
    assert c.execute(query('select count'),('other',)).fetchone()[0]==1
    assert 'resolution=ignore-duplicates' in src and 'c.setInstanceFollowRedirects(false)' in src
    c.close()
print('PASS: real SQLite queue SQL, reopen, retry identical IDs, batch acknowledgement, in-flight inserts and account isolation')
db=sqlite3.connect(':memory:')
db.execute(query('create table waiting'))
for i in range(4):
    db.execute(query('insert into waiting'),('vehicle','reading-'+str(i)))
db.execute(query('insert into waiting'),('other','hidden'))
for window,args,expected in [('order by seq desc',('vehicle',),4),('and seq<? order by seq desc',('vehicle',3),2),('and seq>? order by seq asc',('vehicle',3),4)]:
    assert window in src
    assert db.execute('select seq,payload from waiting where binding=? '+window+' limit 1',args).fetchone()[0]==expected
db.close()
print("PASS: pending samples use latest/older/newer cursors scoped to the current binding")
