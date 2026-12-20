test('the motion test pack builds', async () => {
  await freshFile();
  const pack = await serializePack('spike'), r = await runFile(pack);
  equal(r.steps.filter(s => !s.ok), []);
  equal(r.missing, []);
  equal([r.links, r.variantLinks, r.skipped], [8, 1, 0]);
  equal(r.textDiffers, {});
  const all = figma.root.children[1].findAllWithCriteria({ types: ['COMPONENT_SET'] });
  const bars = (set, version) => all.find(c => c.name === set).children.find(v => v.name === version).children.filter(k => /^Day \d+$/.test(k.name)).slice(0, 15).map(k => Math.round(k.height));
  equal(bars('Test chart', 'Drawn=Yes'), bars('Month strip', 'Data=All spending'));
  equal([...new Set(bars('Test chart', 'Drawn=No'))], [2]);
});
