test('the design file builds completely', async () => {
  const r = await base();
  equal(r.steps.filter(s => !s.ok), []);
  equal(r.screens, 118);
  equal(r.links, 629);
  equal(r.selfLinks, 7);
  equal(Object.keys(r.textDiffers), []);
});
