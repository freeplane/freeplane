'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const viewer = require('../../main/resources/org/freeplane/plugin/svg/dynamic-svg-logic.js');

function node(id, overrides = {}) {
  return {
    id, parentId: 'root', label: id, searchText: id, width: 40, height: 20, artwork: '<svg/>',
    edgeColor: '#123456ff', topOrLeft: false, firstGroup: false, summary: false, summaryHelper: false,
    alwaysUnfolded: false, collapsed: false, contentVisible: true, linkHref: null, linkIconBounds: null,
    noteHtml: null, noteImageText: null, ...overrides
  };
}

function hidden(id, overrides = {}) {
  return node(id, { contentVisible: false, width: 0, height: 0, label: '', searchText: '', artwork: '', ...overrides });
}

function manifest(...children) {
  return {
    rootId: 'root', mapBackgroundColor: '#ffffffff', zoomPercent: 100, notePanelPosition: 'bottom',
    nodes: [node('root', { parentId: null }), ...children],
    links: [], summaries: [], fontFaces: [], glyphPaths: []
  };
}

function open(data) {
  return viewer.startViewer(data, state => state);
}

function rejects(data, message) {
  assert.throws(() => open(data), { name: 'Error', message });
}

test('rejectsInvalidBackgroundColors', () => {
  const data = manifest();
  delete data.mapBackgroundColor;
  rejects(data, 'Invalid dynamic SVG schema');
  for (const mapBackgroundColor of [42, '#ffffff'])
    rejects({ ...data, mapBackgroundColor }, 'Invalid map background color');
});

test('rejectsInvalidEdgeColors', () => {
  const branch = node('branch');
  delete branch.edgeColor;
  rejects(manifest(branch), 'Invalid dynamic SVG schema');
  for (const edgeColor of [true, '#123456', '#123456xz'])
    rejects(manifest(node('branch', { edgeColor })), 'Invalid edge color');
});

test('rejectsInvalidSimulatedEdges', () => {
  const data = manifest(node('branch'));
  const resolved = { shape: 'EDGE_LIKE', color: '#123456ff', alpha: 255 };
  data.links.push({ sourceId: 'root', targetId: 'branch', resolved, geometry: null });
  rejects(data, 'Invalid connector color');
  resolved.color = '#123456';
  resolved.alpha = -1;
  rejects(data, 'Invalid connector color');
});

test('rejectsInvalidNotes', () => {
  rejects(manifest(hidden('excluded', { noteHtml: '<p>Private</p>' })), 'Hidden node contains content');
  rejects(manifest(node('branch', { noteHtml: true })), 'Invalid note fields');
  rejects({ ...manifest(), notePanelPosition: 'middle' }, 'Invalid note panel position');
});

test('rejectsInvalidLinkIcons', () => {
  const linked = node('link', { linkHref: '#root' });
  delete linked.linkIconBounds;
  rejects(manifest(linked), 'Invalid dynamic SVG schema');
  rejects(manifest({ ...linked, linkIconBounds: true }), 'Invalid dynamic SVG schema');
  const bounds = { x: 2, y: 1, width: 10, height: 10 };
  rejects(manifest({ ...linked, linkIconBounds: { ...bounds, x: 31 } }), 'Invalid link icon bounds');
  rejects(manifest(node('unlinked', { linkIconBounds: bounds })), 'Invalid link icon bounds');
  rejects(manifest(hidden('excluded', { linkIconBounds: bounds })), 'Invalid link icon bounds');
});

test('rejectsInvalidZoom', () => {
  const data = manifest();
  delete data.zoomPercent;
  rejects(data, 'Invalid dynamic SVG schema');
  for (const zoomPercent of ['150', 0, 99.5, 3201])
    rejects({ ...data, zoomPercent }, 'Invalid zoom percentage');
});

test('rejectsBeforeRendering', () => {
  const uut = viewer.startViewer;
  const data = manifest(node('disconnected', { parentId: 'disconnected' }));
  assert.throws(() => uut(data, () => assert.fail('Rendered an invalid tree')),
    { name: 'Error', message: 'Manifest must be a single rooted tree' });
});

test('positionsRootUsingVisibleBounds', () => {
  const uut = viewer.rootPan;
  const box = { width: 410, height: 280 };
  const root = { x: 0, y: -10, width: 40, height: 20, visible: true };
  const left = { ...root, x: -100, y: -50 };
  const right = { ...root, x: 200, y: 30 };
  const folded = { ...root, x: -800, y: -100, visible: false };
  assert.deepEqual(uut(box, root, [root], 1.5), { panX: 175, panY: 140 });
  assert.deepEqual(uut(box, root, [root, left], 1.5), { panX: 325, panY: 240 });
  assert.deepEqual(uut(box, root, [root, right], 1.5), { panX: 25, panY: 40 });
  assert.deepEqual(uut(box, root, [root, left, right, folded], 1.5), { panX: 125, panY: 140 });
});

test('centersRootWhenSpaceIsLimited', () => {
  const uut = viewer.rootPan;
  const root = { x: 0, y: -10, width: 40, height: 20, visible: true };
  const child = { ...root, x: 100, y: 80 };
  assert.deepEqual(uut({ width: 60, height: 50 }, root, [root, child], 2), { panX: -10, panY: 25 });
});

test('offersDistinctSortedZoomLevels', () => {
  const uut = viewer.zoomLevels;
  assert.deepEqual(uut(100), [100]);
  assert.deepEqual(uut(80), [80, 100]);
  assert.deepEqual(uut(150), [100, 150]);
});

test('clampsZoomToFreeplaneLimits', () => {
  const uut = viewer.zoomAt;
  for (const [zoomPercent, factor] of [[1, 0.8], [3200, 1.25]]) {
    open({ ...manifest(), zoomPercent });
    const scale = zoomPercent / 100;
    assert.equal(uut({ scale, panX: 0, panY: 0 }, scale * factor, 0, 0).scale, scale);
  }
});

test('preservesZoomAnchor', () => {
  const uut = viewer.zoomAt;
  const view = { scale: 1.5, panX: 10, panY: -10 };
  assert.deepEqual(uut(view, 1, 100, 50), { scale: 1, panX: 40, panY: 10 });
});

test('foldsOnlyEligibleBranches', () => {
  const uut = open(manifest(node('branch'), node('leaf', { parentId: 'branch' }),
    node('fixed', { alwaysUnfolded: true, collapsed: true }), node('child', { parentId: 'fixed' }),
    node('folded', { collapsed: true }), node('target', { parentId: 'folded' })));
  const collapsed = () => uut.nodes.filter(n => n.collapsed).map(n => n.id);
  uut.search('target');
  uut.setAllCollapsed(true);
  assert.deepEqual(collapsed(), ['branch', 'folded']);
  uut.setAllCollapsed(false);
  assert.deepEqual(collapsed(), []);
  assert.equal(uut.query, 'target');
});

test('findsFoldedTextAndPreparedNotes', () => {
  const uut = open(manifest(node('branch', { collapsed: true }),
    node('outlined', { parentId: 'branch', searchText: 'Visible DETAILS' }),
    node('annotated', { noteHtml: '<p>Details</p>' }), hidden('details')));
  uut.notes.set('annotated', { searchText: 'details' });
  uut.layout();
  assert.equal(uut.search('  Details ').id, 'outlined');
  assert.deepEqual(uut.matches.map(n => n.id), ['outlined', 'annotated']);
});

test('wrapsSearchInBothDirections', () => {
  const uut = open(manifest(node('one'), node('only')));
  uut.search('on');
  assert.equal(uut.moveMatch(-1).id, 'only');
  assert.equal(uut.moveMatch(1).id, 'one');
});

test('clearsMissingMatches', () => {
  const uut = open(manifest(node('branch')));
  uut.search('branch');
  assert.equal(uut.search('missing'), undefined);
  assert.equal(uut.moveMatch(1), undefined);
  assert.equal(uut.matchIndex, -1);
  assert.equal(uut.search('   '), undefined);
});

test('revealsOnlyAncestors', () => {
  const uut = open(manifest(node('branch', { collapsed: true }),
    node('nested', { parentId: 'branch', collapsed: true }), node('target', { parentId: 'nested' }),
    node('other', { collapsed: true }), node('unrelated', { parentId: 'other' })));
  uut.expandAncestors(uut.search('target'));
  uut.layout();
  assert.deepEqual(uut.nodes.filter(n => n.visible).map(n => n.id), ['root', 'branch', 'nested', 'target', 'other']);
});

test('resolvesOnlyExportedFragments', () => {
  const uut = open(manifest(node('a b'), hidden('excluded')));
  assert.equal(uut.nodeAtFragment('#a%20b').id, 'a b');
  for (const fragment of ['', '#', '#missing', '#excluded', '#%ff'])
    assert.equal(uut.nodeAtFragment(fragment), null);
});

test('selectsNotesByNode', () => {
  const uut = open(manifest(node('annotated', { noteHtml: '<p>Text</p>' })));
  const note = { searchText: 'text' };
  uut.notes.set('annotated', note);
  assert.equal(uut.select(uut.noteNodes[0]), note);
  uut.setAllCollapsed(true);
  assert.equal(uut.activeId, 'annotated');
  assert.equal(uut.select(uut.root), undefined);
  assert.deepEqual(open(manifest()).noteNodes, []);
});

test('sizesNotesIndependentlyOfContent', () => {
  const uut = viewer.notePanelSize;
  assert.deepEqual(viewer.noteSizes, [0, 25, 50, 75, 100]);
  assert.deepEqual(uut(true, 0), { contentHidden: true, flexBasis: '', noteSize: 0 });
  assert.deepEqual(uut(true, 75), { contentHidden: false, flexBasis: '75%', noteSize: 75 });
  assert.equal(uut(true, 100).noteSize, 100);
  assert.equal(uut(false, 100).noteSize, '');
});

test('usesPaintedOrFallbackLinkBounds', () => {
  const uut = viewer.linkBounds;
  const painted = { x: 2, y: 1, width: 10, height: 10 };
  assert.deepEqual(uut({ linkIconBounds: painted }, 40), painted);
  assert.deepEqual(uut({ width: 64, height: 12 }, 40), { x: 46, y: 0, width: 12, height: 12 });
});

function connector(shape, geometry) {
  return {
    resolved: { shape },
    geometry: {
      sourceAnchor: { x: 1, y: 2 }, targetAnchor: { x: 3, y: 4 },
      arrowPolygons: [{ end: 'target', points: [{ x: 0, y: 0 }, { x: -3, y: 1 }, { x: -3, y: -1 }] }],
      ...geometry
    }
  };
}

test('rotatesLineArrows', () => {
  const uut = viewer.connectorGeometry;
  const line = uut(connector('LINE'), { x: 2, y: 0 }, { x: 0, y: 10 });
  assert.deepEqual(line.arrows, [{ end: 'target', points: '3,14 2,11 4,11' }]);
});

test('omitsArrowsForCoincidentEndpoints', () => {
  const uut = viewer.connectorGeometry;
  assert.deepEqual(uut(connector('LINE'), { x: 2, y: 2 }, { x: 0, y: 0 }), { d: 'M3,4 L3,4', arrows: [] });
});

test('keepsBendsRelativeToEndpoints', () => {
  const uut = viewer.connectorGeometry;
  const link = connector('LINEAR_PATH', { sourceBend: { x: 6, y: 0 }, targetBend: { x: -6, y: 0 } });
  const path = uut(link, { x: 10, y: 20 }, { x: 30, y: 40 });
  assert.equal(path.d, 'M11,22 L17,22 L27,44 L33,44');
  assert.equal(path.arrows[0].points, '33,44 30,45 30,43');
});

test('anchorsSelfLinks', () => {
  const uut = viewer.connectorGeometry;
  const link = connector('CUBIC_CURVE', { sourceControl: { x: 5, y: -6 }, targetControl: { x: 7, y: 8 } });
  const endpoint = { x: 10, y: 20 };
  assert.equal(uut(link, endpoint, endpoint).d, 'M11,22 C16,16 20,32 13,24');
});

test('routesSimulatedEdges', () => {
  const uut = viewer.connectorGeometry;
  const link = { resolved: { shape: 'EDGE_LIKE' }, geometry: null };
  const from = { x: 10, y: 0, width: 20, height: 10 };
  assert.equal(uut(link, from, { ...from, x: 100 }).d, 'M56,5 C78,5 78,5 100,5');
  assert.equal(uut(link, from, { ...from, x: -50 }).d, 'M10,5 C-10,5 -10,5 -30,5');
  assert.equal(uut(link, from, { ...from, y: 20 }).d, 'M30,5 C30,5 30,25 30,25');
});

test('attachesSummaryLabelsToVisibleGroups', () => {
  const helper = { alwaysUnfolded: true, summaryHelper: true };
  const data = manifest(hidden('start', { ...helper, firstGroup: true }), node('member'),
    hidden('marker', { ...helper, summary: true }), node('label', { parentId: 'marker' }));
  data.summaries.push({ parentId: 'root', startMarkerId: 'start', markerId: 'marker',
    memberIds: ['member'], summaryChildIds: ['label'] });
  const uut = open(data);
  const brackets = uut.layout();
  const label = uut.search('label');
  assert.deepEqual(uut.edgeOrigin(label, brackets).members.map(n => n.id), ['member']);
  uut.root.collapsed = true;
  assert.equal(uut.layout().size, 0);
});
